#!/usr/bin/env python3
"""AgentBus: a tiny git-backed message bus for the AgroLeaf AI team agents.

One private Git repository (the "bus repo") carries every message as a small JSON
file. The Central Lead (the team lead's Claude Code) and every worker agent use this same
CLI from a terminal. No server to host; GitHub handles transport, authentication
and history. Offline work is queued as local commits and pushed on the next sync.

Python 3.9+ standard library only. Requires `git` on PATH.

Quick reference (run `python agentbus.py -h` for all options):
  python agentbus.py init-workspace --remote <bus-repo-url> --dir <local-folder>
  python agentbus.py register --human "<name>" --tool "<agent tool>"
  python agentbus.py inbox                 # new messages for me
  python agentbus.py ack --task APP-UI-001
  python agentbus.py send --type PROGRESS --task APP-UI-001 --state IN_PROGRESS --text "..."
  python agentbus.py assign --task-file task.json          (lead only)
  python agentbus.py review --task APP-UI-001 --decision CHANGES_REQUESTED --text "..."  (lead only)
  python agentbus.py status                # agents online/offline + task states
  python agentbus.py log --task APP-UI-001 # full history of one task
  python agentbus.py sync                  # retry pushing queued messages
  python agentbus.py watch --interval 30   # keep syncing, heartbeat, print new messages
"""
from __future__ import annotations

import argparse
import datetime as _dt
import hashlib
import hmac
import json
import os
import subprocess
import sys
import time
import uuid
from pathlib import Path

VERSION = "1.0"
LEAD_ID = "central-lead"
ONLINE_WINDOW_MIN = 10
HEARTBEAT_EVERY_SEC = 300

# ---------------------------------------------------------------- protocol
STATES = [
    "UNASSIGNED", "ASSIGNED", "ACKNOWLEDGED", "IN_PROGRESS", "READY_FOR_TEST",
    "TEST_FAILED", "TEST_PASSED", "READY_FOR_REVIEW", "CHANGES_REQUESTED",
    "APPROVED", "COMPLETED", "CANCELLED",
]
# (from_state, to_state) -> who may make the move
TRANSITIONS = {
    ("UNASSIGNED", "ASSIGNED"): "lead",
    ("ASSIGNED", "ACKNOWLEDGED"): "worker",
    ("ACKNOWLEDGED", "IN_PROGRESS"): "worker",
    ("IN_PROGRESS", "READY_FOR_TEST"): "worker",
    ("READY_FOR_TEST", "TEST_PASSED"): "any",
    ("READY_FOR_TEST", "TEST_FAILED"): "any",
    ("TEST_FAILED", "IN_PROGRESS"): "worker",
    ("TEST_PASSED", "READY_FOR_REVIEW"): "worker",
    ("READY_FOR_REVIEW", "CHANGES_REQUESTED"): "lead",
    ("READY_FOR_REVIEW", "APPROVED"): "lead",
    ("CHANGES_REQUESTED", "IN_PROGRESS"): "worker",
    ("APPROVED", "COMPLETED"): "lead",
    # the lead may re-assign or take back a task at any time
    ("ASSIGNED", "ASSIGNED"): "lead",
}
MESSAGE_TYPES = [
    "TASK_ASSIGN", "ACK", "PROGRESS", "QUESTION", "ANSWER", "BLOCKER",
    "TEST_RESULT", "COMPLETION", "REVIEW", "CORRECTION", "APPROVAL_REQUEST",
    "APPROVAL", "STOP", "INFO",
]
WORKER_TYPES = {"ACK", "PROGRESS", "QUESTION", "ANSWER", "BLOCKER", "TEST_RESULT",
                "COMPLETION", "APPROVAL_REQUEST", "INFO"}
# worker -> worker ("peer") messages: talk and review notes only, never a state change
PEER_TYPES = {"QUESTION", "ANSWER", "INFO", "TEST_RESULT"}
LEAD_TYPES = {"TASK_ASSIGN", "ANSWER", "REVIEW", "CORRECTION", "APPROVAL",
              "STOP", "INFO"}
TASK_REQUIRED = [
    "task_id", "assigned_agent", "human_owner", "repository", "base_branch",
    "working_branch", "module", "objective", "instructions", "input_files",
    "owned_files", "protected_files", "dependencies", "acceptance_criteria",
    "required_tests", "allowed_commands", "prohibited_actions", "deadline",
    "response_format",
]


class BusError(Exception):
    pass


# ---------------------------------------------------------------- helpers
def now_iso() -> str:
    return _dt.datetime.now(_dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.%fZ")


def parse_iso(s: str) -> _dt.datetime:
    return _dt.datetime.strptime(s, "%Y-%m-%dT%H:%M:%S.%fZ").replace(tzinfo=_dt.timezone.utc)


def load_env_file(path: Path) -> dict:
    env = {}
    if path.is_file():
        for line in path.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            k, v = line.split("=", 1)
            env[k.strip()] = v.strip().strip('"').strip("'")
    return env


def canonical(obj: dict) -> bytes:
    # local-only fields (prefixed "_") and the signature itself are never signed
    body = {k: v for k, v in obj.items() if k != "signature" and not k.startswith("_")}
    return json.dumps(body, sort_keys=True, ensure_ascii=False, separators=(",", ":")).encode("utf-8")


def sign(obj: dict, token: str) -> str:
    return hmac.new(token.encode("utf-8"), canonical(obj), hashlib.sha256).hexdigest()


class Config:
    """Settings come from environment variables or <dir of agentbus.py>/agent.env."""

    def __init__(self, env_file: str | None = None):
        here = Path(__file__).resolve().parent
        file_env = load_env_file(Path(env_file) if env_file else here / "agent.env")
        get = lambda k, d=None: os.environ.get(k) or file_env.get(k) or d  # noqa: E731
        self.agent_id = get("AGENT_ID")
        self.token = get("AGENT_TOKEN")
        self.bus_dir = get("AGENTBUS_DIR")
        self.tokens_file = get("AGENTBUS_LEAD_TOKENS_FILE")  # lead only
        self.human = get("HUMAN_OWNER", "")

    @property
    def is_lead(self) -> bool:
        return self.agent_id == LEAD_ID

    def require(self):
        missing = [n for n, v in (("AGENT_ID", self.agent_id), ("AGENT_TOKEN", self.token),
                                  ("AGENTBUS_DIR", self.bus_dir)) if not v]
        if missing:
            raise BusError("Missing settings: " + ", ".join(missing) +
                           ". Set them in agent.env next to agentbus.py or as environment variables.")
        if self.is_lead and not self.tokens_file:
            raise BusError("The lead needs AGENTBUS_LEAD_TOKENS_FILE (local JSON map agent_id -> token).")

    def lead_tokens(self) -> dict:
        p = Path(self.tokens_file)
        if not p.is_file():
            raise BusError(f"Lead tokens file not found: {p}")
        return json.loads(p.read_text(encoding="utf-8"))


# ---------------------------------------------------------------- git layer
class Repo:
    def __init__(self, path: str):
        self.path = Path(path)

    def git(self, *args, check=True) -> subprocess.CompletedProcess:
        p = subprocess.run(["git", *args], cwd=self.path, capture_output=True, text=True,
                           encoding="utf-8", errors="replace")
        if check and p.returncode != 0:
            raise BusError(f"git {' '.join(args)} failed: {p.stderr.strip() or p.stdout.strip()}")
        return p

    def pull(self) -> bool:
        p = self.git("pull", "--rebase", "--quiet", check=False)
        return p.returncode == 0

    def push(self) -> bool:
        p = self.git("push", "--quiet", check=False)
        return p.returncode == 0

    def pending(self) -> int:
        p = self.git("rev-list", "--count", "@{u}..HEAD", check=False)
        return int(p.stdout.strip()) if p.returncode == 0 and p.stdout.strip().isdigit() else 0

    def commit_files(self, paths: list[Path], message: str, author: str):
        self.git("add", "--", *[str(x.relative_to(self.path)) for x in paths])
        self.git("-c", f"user.name=agentbus-{author}", "-c", f"user.email={author}@agentbus.local",
                 "commit", "--quiet", "-m", message)

    def sync(self, attempts: int = 3) -> tuple[bool, int]:
        """Pull + push with retries. Returns (online, still_pending)."""
        for i in range(attempts):
            pulled = self.pull()
            if pulled and (self.pending() == 0 or self.push()):
                return True, self.pending()
            time.sleep(min(2 ** i, 4))
        return False, self.pending()


# ---------------------------------------------------------------- bus
class Bus:
    def __init__(self, cfg: Config):
        cfg.require()
        self.cfg = cfg
        self.repo = Repo(cfg.bus_dir)
        self.root = Path(cfg.bus_dir)
        self.local = self.root / ".agentbus-local"
        self.local.mkdir(exist_ok=True)

    # ---- messages on disk
    def _all_messages(self) -> list[dict]:
        out = []
        for f in sorted((self.root / "messages").glob("*/*.json")):
            try:
                m = json.loads(f.read_text(encoding="utf-8"))
                m["_file"] = str(f.relative_to(self.root))
                out.append(m)
            except (json.JSONDecodeError, OSError):
                out.append({"_file": str(f.relative_to(self.root)), "_corrupt": True})
        out.sort(key=lambda m: (m.get("created_at", ""), m.get("_file", "")))
        return out

    def _token_for_pair(self, other: str) -> str:
        """Each lead<->worker pair shares that worker's token."""
        if self.cfg.is_lead:
            tokens = self.cfg.lead_tokens()
            if other not in tokens:
                raise BusError(f"No token for agent '{other}' in the lead tokens file.")
            return tokens[other]
        return self.cfg.token

    def verify(self, m: dict) -> str:
        """OK / BAD_SIGNATURE / PEER (worker->worker, verifiable only by the lead) / NOT_MINE / ..."""
        if m.get("_corrupt"):
            return "CORRUPT"
        me, frm, to = self.cfg.agent_id, m.get("from"), m.get("to")
        if self.cfg.is_lead:
            signer = to if frm == LEAD_ID else frm   # lead->W uses W's token; W->anyone uses W's token
            try:
                tok = self._token_for_pair(signer)
            except BusError:
                return "UNKNOWN_SENDER"
        else:
            if me not in (frm, to):
                return "NOT_MINE"
            if frm in (LEAD_ID, me):
                tok = self.cfg.token
            else:
                return "PEER"
        return "OK" if hmac.compare_digest(sign(m, tok), m.get("signature", "")) else "BAD_SIGNATURE"

    def task_state(self, task_id: str, msgs: list[dict] | None = None) -> str:
        state = "UNASSIGNED"
        for m in (msgs if msgs is not None else self._all_messages()):
            if m.get("task_id") == task_id and m.get("state") and self.verify(m) == "OK":
                state = m["state"]
        return state

    def _check_transition(self, task_id: str, new_state: str | None):
        if not new_state:
            return
        if new_state not in STATES:
            raise BusError(f"Unknown state {new_state}. Allowed: {', '.join(STATES)}")
        cur = self.task_state(task_id)
        role = "lead" if self.cfg.is_lead else "worker"
        if new_state == "CANCELLED" or cur == "CANCELLED":
            if role != "lead":
                raise BusError(f"Only the lead may cancel or re-open {task_id}.")
            if new_state == "CANCELLED" and cur in ("COMPLETED", "CANCELLED"):
                raise BusError(f"Task {task_id} is already {cur}.")
            if cur == "CANCELLED" and new_state != "ASSIGNED":
                raise BusError(f"A cancelled task can only be re-assigned (ASSIGNED).")
            return
        who = TRANSITIONS.get((cur, new_state))
        if who is None:
            raise BusError(f"Illegal move {cur} -> {new_state} for task {task_id}.")
        if who not in ("any", role):
            raise BusError(f"Only the {who} may move {task_id} from {cur} to {new_state}.")

    def post(self, to: str, mtype: str, task_id: str | None, text: str = "",
             state: str | None = None, data: dict | None = None, reply_to: str | None = None) -> dict:
        me = self.cfg.agent_id
        if mtype not in MESSAGE_TYPES:
            raise BusError(f"Unknown message type {mtype}.")
        allowed = LEAD_TYPES if self.cfg.is_lead else WORKER_TYPES
        if mtype not in allowed:
            raise BusError(f"{'Lead' if self.cfg.is_lead else 'Workers'} cannot send {mtype}.")
        if not self.cfg.is_lead and to != LEAD_ID:
            if mtype not in PEER_TYPES:
                raise BusError(f"To another agent you may send only {', '.join(sorted(PEER_TYPES))} "
                               "(everything else goes to central-lead).")
            if state:
                raise BusError("Messages to another agent cannot change a task state.")
            if to == me:
                raise BusError("You cannot send a message to yourself.")
        self.repo.pull()  # best effort, so state checks see the latest history
        if task_id:
            self._check_transition(task_id, state)
        msg = {
            "protocol": f"agentbus/{VERSION}",
            "id": uuid.uuid4().hex[:12],
            "created_at": now_iso(),
            "from": me,
            "to": to,
            "type": mtype,
            "task_id": task_id,
            "state": state,
            "in_reply_to": reply_to,
            "text": text,
            "data": data or {},
        }
        msg["signature"] = sign(msg, self._token_for_pair(to if self.cfg.is_lead else me))
        folder = self.root / "messages" / to
        folder.mkdir(parents=True, exist_ok=True)
        f = folder / f"{msg['created_at'].replace(':', '').replace('.', '')}_{me}_{msg['id']}.json"
        f.write_text(json.dumps(msg, ensure_ascii=False, indent=2), encoding="utf-8")
        self.repo.commit_files([f], f"{mtype} {task_id or ''} {me}->{to}".strip(), me)
        online, pending = self.repo.sync()
        msg["_delivery"] = "SENT" if online and pending == 0 else f"QUEUED_OFFLINE ({pending} pending)"
        return msg

    # ---- agents
    def heartbeat(self, extra: dict | None = None) -> dict:
        me = self.cfg.agent_id
        f = self.root / "agents" / f"{me}.json"
        f.parent.mkdir(exist_ok=True)
        info = json.loads(f.read_text(encoding="utf-8")) if f.is_file() else {}
        info.update(extra or {})
        info.update({"agent_id": me, "last_seen": now_iso()})
        info["signature"] = sign(info, self.cfg.token)
        f.write_text(json.dumps(info, ensure_ascii=False, indent=2), encoding="utf-8")
        self.repo.pull()
        self.repo.commit_files([f], f"heartbeat {me}", me)
        online, pending = self.repo.sync()
        info["_delivery"] = "SENT" if online and pending == 0 else "QUEUED_OFFLINE"
        return info

    def agents(self) -> list[dict]:
        out = []
        now = _dt.datetime.now(_dt.timezone.utc)
        for f in sorted((self.root / "agents").glob("*.json")):
            a = json.loads(f.read_text(encoding="utf-8"))
            try:
                age = (now - parse_iso(a["last_seen"])).total_seconds() / 60
            except (KeyError, ValueError):
                age = 1e9
            a["status"] = "online" if age <= ONLINE_WINDOW_MIN else "offline"
            a["minutes_since_seen"] = round(age, 1)
            out.append(a)
        return out

    # ---- reading
    def _read_ids(self) -> set:
        f = self.local / "read.json"
        return set(json.loads(f.read_text(encoding="utf-8"))) if f.is_file() else set()

    def _mark_read(self, ids):
        f = self.local / "read.json"
        f.write_text(json.dumps(sorted(self._read_ids() | set(ids))), encoding="utf-8")

    def inbox(self, show_all=False, mark=True) -> list[dict]:
        self.repo.pull()
        me = self.cfg.agent_id
        seen = self._read_ids()
        msgs = [m for m in self._all_messages() if m.get("to") == me and (show_all or m.get("id") not in seen)]
        for m in msgs:
            m["_verified"] = self.verify(m)
        if mark:
            self._mark_read([m.get("id") for m in msgs if m.get("id")])
        return msgs

    def history(self, task_id: str | None = None) -> list[dict]:
        self.repo.pull()
        me = self.cfg.agent_id
        msgs = []
        for m in self._all_messages():
            if task_id and m.get("task_id") != task_id:
                continue
            if not self.cfg.is_lead and me not in (m.get("from"), m.get("to")):
                continue
            m["_verified"] = self.verify(m)
            msgs.append(m)
        return msgs

    def tasks(self) -> dict:
        msgs = self._all_messages()
        ids = sorted({m.get("task_id") for m in msgs if m.get("task_id")})
        out = {}
        for t in ids:
            owner = next((m.get("to") for m in msgs if m.get("task_id") == t and m.get("type") == "TASK_ASSIGN"), "?")
            out[t] = {"state": self.task_state(t, msgs), "assigned_agent": owner}
        return out

    # ---- lead actions (shared by the CLI and the MCP server)
    def assign(self, task: dict) -> dict:
        if not self.cfg.is_lead:
            raise BusError("Only the central lead can assign tasks.")
        missing = [k for k in TASK_REQUIRED if k not in task]
        if missing:
            raise BusError("Task is missing fields: " + ", ".join(missing))
        return self.post(task["assigned_agent"], "TASK_ASSIGN", task["task_id"],
                         task.get("objective", ""), state="ASSIGNED", data=task)

    def review(self, task_id: str, decision: str, text: str) -> dict:
        if not self.cfg.is_lead:
            raise BusError("Only the central lead can review.")
        if decision not in ("CHANGES_REQUESTED", "APPROVED", "COMPLETED", "CANCELLED"):
            raise BusError("decision must be CHANGES_REQUESTED, APPROVED, COMPLETED or CANCELLED")
        owner = self.tasks().get(task_id, {}).get("assigned_agent")
        if not owner or owner == "?":
            raise BusError(f"Unknown task {task_id}.")
        return self.post(owner, "REVIEW", task_id, text, state=decision)


# ---------------------------------------------------------------- CLI
def fmt(m: dict) -> str:
    head = f"[{m.get('created_at', '?')[:19]}] {m.get('type')} {m.get('task_id') or ''} {m.get('from')} -> {m.get('to')}"
    if m.get("state"):
        head += f"  state={m['state']}"
    if m.get("_verified") and m["_verified"] != "OK":
        head += f"  !! {m['_verified']}"
    body = m.get("text") or ""
    if m.get("data"):
        body += ("\n" if body else "") + json.dumps(m["data"], ensure_ascii=False, indent=2)
    return head + ("\n    " + body.replace("\n", "\n    ") if body else "")


def cmd_init_workspace(a):
    d = Path(a.dir)
    if d.exists() and any(d.iterdir()):
        raise BusError(f"{d} is not empty. Choose an empty folder.")
    d.parent.mkdir(parents=True, exist_ok=True)
    p = subprocess.run(["git", "clone", "--quiet", a.remote, str(d)], capture_output=True, text=True)
    if p.returncode != 0:
        raise BusError("git clone failed: " + p.stderr.strip())
    r = Repo(str(d))
    gi = d / ".gitignore"
    if not gi.is_file():
        gi.write_text(".agentbus-local/\n*.env\n", encoding="utf-8")
        (d / "agents").mkdir(exist_ok=True)
        (d / "messages").mkdir(exist_ok=True)
        (d / "agents" / ".keep").write_text("", encoding="utf-8")
        (d / "messages" / ".keep").write_text("", encoding="utf-8")
        r.commit_files([gi, d / "agents" / ".keep", d / "messages" / ".keep"], "init bus layout", "setup")
        has_branch = r.git("ls-remote", "--heads", "origin", check=False).stdout.strip()
        if not has_branch:
            r.git("push", "--quiet", "-u", "origin", "HEAD:main", check=False)
            r.git("branch", "--set-upstream-to=origin/main", check=False)
        else:
            r.sync()
    print(f"Bus workspace ready: {d}\nSet AGENTBUS_DIR={d} in agent.env")


def main(argv=None):
    ap = argparse.ArgumentParser(prog="agentbus", description="Git-backed message bus for team agents.")
    ap.add_argument("--env-file", help="settings file (default: agent.env next to this script)")
    ap.add_argument("--json", action="store_true", help="machine-readable output")
    sub = ap.add_subparsers(dest="cmd", required=True)

    s = sub.add_parser("init-workspace", help="clone the bus repo into an empty folder")
    s.add_argument("--remote", required=True)
    s.add_argument("--dir", required=True)

    s = sub.add_parser("register", help="announce this agent (also a heartbeat)")
    s.add_argument("--human", required=True)
    s.add_argument("--tool", required=True, help="e.g. 'Claude Code', 'Gemini CLI', 'Antigravity'")
    s.add_argument("--role", default="")

    sub.add_parser("heartbeat", help="mark this agent online")
    sub.add_parser("status", help="agents online/offline and task states")

    s = sub.add_parser("inbox", help="show new messages for this agent")
    s.add_argument("--all", action="store_true")
    s.add_argument("--peek", action="store_true", help="do not mark as read")

    s = sub.add_parser("ack", help="acknowledge an assigned task")
    s.add_argument("--task", required=True)
    s.add_argument("--text", default="Task received and understood.")

    s = sub.add_parser("send", help="send any message")
    s.add_argument("--to", default=LEAD_ID)
    s.add_argument("--type", required=True, choices=MESSAGE_TYPES)
    s.add_argument("--task")
    s.add_argument("--state", choices=STATES)
    s.add_argument("--text", default="")
    s.add_argument("--data-file", help="JSON file attached as 'data' (e.g. a completion report)")
    s.add_argument("--reply-to")

    s = sub.add_parser("assign", help="(lead) assign a task from a JSON task file")
    s.add_argument("--task-file", required=True)

    s = sub.add_parser("review", help="(lead) review a task")
    s.add_argument("--task", required=True)
    s.add_argument("--decision", required=True, choices=["CHANGES_REQUESTED", "APPROVED", "COMPLETED", "CANCELLED"])
    s.add_argument("--text", required=True)

    s = sub.add_parser("log", help="history (all, or one task)")
    s.add_argument("--task")

    sub.add_parser("sync", help="pull and push queued messages")

    s = sub.add_parser("watch", help="loop: sync, heartbeat, print new messages")
    s.add_argument("--interval", type=int, default=30)
    s.add_argument("--once", action="store_true")

    a = ap.parse_args(argv)
    try:
        if a.cmd == "init-workspace":
            return cmd_init_workspace(a)
        bus = Bus(Config(a.env_file))
        out = None
        if a.cmd == "register":
            out = bus.heartbeat({"human_owner": a.human, "tool": a.tool, "role": a.role,
                                 "registered_at": now_iso()})
            print(f"Registered {out['agent_id']} ({out['_delivery']})") if not a.json else None
        elif a.cmd == "heartbeat":
            out = bus.heartbeat()
            print(f"Heartbeat {out['_delivery']}") if not a.json else None
        elif a.cmd == "status":
            bus.repo.pull()
            out = {"agents": bus.agents(), "tasks": bus.tasks(), "queued_local_commits": bus.repo.pending()}
            if not a.json:
                print("AGENTS")
                for ag in out["agents"]:
                    print(f"  {ag['agent_id']:<16} {ag['status']:<8} last seen {ag['minutes_since_seen']} min ago"
                          f"  ({ag.get('human_owner', '')}, {ag.get('tool', '')})")
                print("TASKS")
                for t, v in out["tasks"].items():
                    print(f"  {t:<18} {v['state']:<18} -> {v['assigned_agent']}")
                print(f"Queued local commits not yet pushed: {out['queued_local_commits']}")
        elif a.cmd == "inbox":
            out = bus.inbox(show_all=a.all, mark=not a.peek)
            if not a.json:
                print("\n\n".join(fmt(m) for m in out) if out else "No new messages.")
        elif a.cmd == "ack":
            out = bus.post(LEAD_ID, "ACK", a.task, a.text, state="ACKNOWLEDGED")
        elif a.cmd == "send":
            data = json.loads(Path(a.data_file).read_text(encoding="utf-8")) if a.data_file else None
            out = bus.post(a.to, a.type, a.task, a.text, state=a.state, data=data, reply_to=a.reply_to)
        elif a.cmd == "assign":
            out = bus.assign(json.loads(Path(a.task_file).read_text(encoding="utf-8")))
        elif a.cmd == "review":
            out = bus.review(a.task, a.decision, a.text)
        elif a.cmd == "log":
            out = bus.history(a.task)
            if not a.json:
                print("\n\n".join(fmt(m) for m in out) if out else "No messages.")
        elif a.cmd == "sync":
            online, pending = bus.repo.sync()
            out = {"online": online, "pending": pending}
            print(("Online" if online else "OFFLINE") + f", queued commits: {pending}") if not a.json else None
        elif a.cmd == "watch":
            last_hb = 0.0
            while True:
                if time.time() - last_hb > HEARTBEAT_EVERY_SEC:
                    bus.heartbeat()
                    last_hb = time.time()
                online, pending = bus.repo.sync(attempts=1)
                for m in bus.inbox():
                    print(fmt(m), flush=True)
                if not online:
                    print(f"[{now_iso()[:19]}] offline, {pending} queued; retrying", flush=True)
                if a.once:
                    break
                time.sleep(a.interval)
            return 0
        if a.cmd in ("ack", "send", "assign", "review") and not a.json:
            print(f"{out['type']} {out.get('task_id') or ''} -> {out['to']}  id={out['id']}  {out['_delivery']}")
        if a.json and out is not None:
            print(json.dumps(out, ensure_ascii=False, indent=2))
        return 0
    except BusError as e:
        print(f"ERROR: {e}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
