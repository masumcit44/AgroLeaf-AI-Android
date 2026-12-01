#!/usr/bin/env python3
"""AgentBus MCP server (stdio, newline-delimited JSON-RPC 2.0). Python standard library only.

Exposes the AgentBus as MCP tools, so any MCP-capable agent (Claude Code, Antigravity,
VS Code Copilot agent mode, OpenCode, Kilo) can talk to the Central Lead and to other agents
without typing terminal commands.

Settings: the same agent.env as agentbus.py (next to this file), or set AGENTBUS_ENV_FILE.
The server never returns AGENT_TOKEN or any other secret.
"""
from __future__ import annotations

import io
import json
import os
import sys
import traceback
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import agentbus as ab  # noqa: E402

SERVER_INFO = {"name": "agentbus", "version": ab.VERSION}
DEFAULT_PROTOCOL = "2025-06-18"

_bus = None


def bus() -> ab.Bus:
    global _bus
    if _bus is None:
        _bus = ab.Bus(ab.Config(os.environ.get("AGENTBUS_ENV_FILE")))
    return _bus


def clean(obj):
    """Drop local-only fields and signatures from returned data."""
    if isinstance(obj, list):
        return [clean(x) for x in obj]
    if isinstance(obj, dict):
        return {k: clean(v) for k, v in obj.items() if k != "signature" and not (k.startswith("_") and k not in ("_verified", "_delivery"))}
    return obj


S = {"type": "string"}
TOOLS = [
    {"name": "bus_whoami", "description": "Show this agent's ID, role (lead/worker) and bus folder. Call first.",
     "inputSchema": {"type": "object", "properties": {}}},
    {"name": "bus_status", "description": "List agents (online/offline) and every task with its state.",
     "inputSchema": {"type": "object", "properties": {}}},
    {"name": "bus_inbox", "description": "New messages for this agent (tasks, corrections, reviews, peer notes). Marks them read unless peek=true.",
     "inputSchema": {"type": "object", "properties": {"all": {"type": "boolean"}, "peek": {"type": "boolean"}}}},
    {"name": "bus_ack", "description": "Acknowledge an assigned task (state -> ACKNOWLEDGED).",
     "inputSchema": {"type": "object", "properties": {"task_id": S, "text": S}, "required": ["task_id"]}},
    {"name": "bus_send", "description": (
        "Send a message. Workers: to 'central-lead' any of ACK, PROGRESS, QUESTION, ANSWER, BLOCKER, TEST_RESULT, "
        "COMPLETION, APPROVAL_REQUEST, INFO (with optional state); to another agent only QUESTION, ANSWER, INFO, "
        "TEST_RESULT and never a state. Lead: TASK_ASSIGN, ANSWER, REVIEW, CORRECTION, APPROVAL, STOP, INFO. "
        "Put structured reports (WORKER_RESPONSE_TEMPLATE.json blocks) in 'data'."),
     "inputSchema": {"type": "object", "properties": {
         "to": {"type": "string", "default": "central-lead"}, "type": {"type": "string", "enum": ab.MESSAGE_TYPES},
         "task_id": S, "state": {"type": "string", "enum": ab.STATES}, "text": S, "data": {"type": "object"},
         "reply_to": S}, "required": ["type", "text"]}},
    {"name": "bus_log", "description": "Message history (all visible, or one task).",
     "inputSchema": {"type": "object", "properties": {"task_id": S}}},
    {"name": "bus_sync", "description": "Pull new messages and push any queued (offline) messages.",
     "inputSchema": {"type": "object", "properties": {}}},
    {"name": "bus_heartbeat", "description": "Mark this agent online now.",
     "inputSchema": {"type": "object", "properties": {}}},
    {"name": "bus_assign", "description": "LEAD ONLY. Assign a task. 'task' must contain every field of CENTRAL_LEAD_TASK_TEMPLATE.json.",
     "inputSchema": {"type": "object", "properties": {"task": {"type": "object"}}, "required": ["task"]}},
    {"name": "bus_review", "description": "LEAD ONLY. Review a task: CHANGES_REQUESTED, APPROVED, COMPLETED or CANCELLED.",
     "inputSchema": {"type": "object", "properties": {"task_id": S, "decision": {"type": "string",
                     "enum": ["CHANGES_REQUESTED", "APPROVED", "COMPLETED", "CANCELLED"]}, "text": S},
                     "required": ["task_id", "decision", "text"]}},
]


def call_tool(name: str, a: dict):
    b = bus()
    if name == "bus_whoami":
        return {"agent_id": b.cfg.agent_id, "role": "lead" if b.cfg.is_lead else "worker", "bus_dir": str(b.root),
                "human_owner": b.cfg.human}
    if name == "bus_status":
        b.repo.pull()
        return {"agents": b.agents(), "tasks": b.tasks(), "queued_local_commits": b.repo.pending()}
    if name == "bus_inbox":
        return b.inbox(show_all=bool(a.get("all")), mark=not a.get("peek"))
    if name == "bus_ack":
        return b.post(ab.LEAD_ID, "ACK", a["task_id"], a.get("text") or "Task received and understood.", state="ACKNOWLEDGED")
    if name == "bus_send":
        return b.post(a.get("to") or ab.LEAD_ID, a["type"], a.get("task_id"), a.get("text", ""),
                      state=a.get("state"), data=a.get("data"), reply_to=a.get("reply_to"))
    if name == "bus_log":
        return b.history(a.get("task_id"))
    if name == "bus_sync":
        online, pending = b.repo.sync()
        return {"online": online, "queued_local_commits": pending}
    if name == "bus_heartbeat":
        return b.heartbeat()
    if name == "bus_assign":
        return b.assign(a["task"])
    if name == "bus_review":
        return b.review(a["task_id"], a["decision"], a["text"])
    raise ab.BusError(f"Unknown tool {name}")


def handle(msg: dict):
    mid, method, params = msg.get("id"), msg.get("method"), msg.get("params") or {}
    if mid is None:  # notification (e.g. notifications/initialized)
        return None
    if method == "initialize":
        return {"jsonrpc": "2.0", "id": mid, "result": {
            "protocolVersion": params.get("protocolVersion") or DEFAULT_PROTOCOL,
            "capabilities": {"tools": {"listChanged": False}}, "serverInfo": SERVER_INFO,
            "instructions": "AgentBus for team EU_SHADOW. Call bus_whoami, then bus_inbox. Follow the task's owned/protected files."}}
    if method == "ping":
        return {"jsonrpc": "2.0", "id": mid, "result": {}}
    if method == "tools/list":
        return {"jsonrpc": "2.0", "id": mid, "result": {"tools": TOOLS}}
    if method == "tools/call":
        name, args = params.get("name"), params.get("arguments") or {}
        try:
            with redirect_stdout(io.StringIO()):  # never let library prints corrupt the stdio channel
                result = clean(call_tool(name, args))
            text, err = json.dumps(result, ensure_ascii=False, indent=2), False
        except ab.BusError as e:
            text, err = f"ERROR: {e}", True
        except KeyError as e:
            text, err = f"ERROR: missing argument {e}", True
        except Exception as e:  # report, do not crash the server
            text, err = f"ERROR: {type(e).__name__}: {e}\n{traceback.format_exc(limit=2)}", True
        return {"jsonrpc": "2.0", "id": mid, "result": {"content": [{"type": "text", "text": text}], "isError": err}}
    return {"jsonrpc": "2.0", "id": mid, "error": {"code": -32601, "message": f"Method not found: {method}"}}


def main():
    stdin = io.TextIOWrapper(sys.stdin.buffer, encoding="utf-8")
    stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8", newline="\n")
    for line in stdin:
        line = line.strip()
        if not line:
            continue
        try:
            msg = json.loads(line)
        except json.JSONDecodeError:
            stdout.write(json.dumps({"jsonrpc": "2.0", "id": None, "error": {"code": -32700, "message": "Parse error"}}) + "\n")
            stdout.flush()
            continue
        resp = handle(msg)
        if resp is not None:
            stdout.write(json.dumps(resp, ensure_ascii=False) + "\n")
            stdout.flush()


if __name__ == "__main__":
    main()
