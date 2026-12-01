# agent-coordination

`agentbus.py`: a git-backed message bus between the Central Lead (the team lead's Claude Code) and the team's agents. It needs only the Python standard library and `git`.

## Setup (each PC)

```
mkdir C:\AgroLeaf\agent-coordination
copy agentbus.py C:\AgroLeaf\agent-coordination\
copy ..\TEAM_AGENT_CONFIG_TEMPLATE.env C:\AgroLeaf\agent-coordination\agent.env   (then fill it in)
cd C:\AgroLeaf\agent-coordination
python agentbus.py init-workspace --remote <TEAM_SERVER_URL> --dir C:\AgroLeaf\bus
python agentbus.py register --human "<your name>" --tool "<your agent>"
```

## Daily commands

| Purpose | Command |
|---|---|
| New messages | `python agentbus.py inbox` |
| Acknowledge | `python agentbus.py ack --task <ID>` |
| Progress | `python agentbus.py send --type PROGRESS --task <ID> --state IN_PROGRESS --text "..."` |
| Question | `python agentbus.py send --type QUESTION --task <ID> --text "..."` |
| Blocker | `python agentbus.py send --type BLOCKER --task <ID> --text "..." --data-file blocker.json` |
| Ready for test | `python agentbus.py send --type TEST_RESULT --task <ID> --state READY_FOR_TEST --text "..."` |
| Tests passed / failed | `... --state TEST_PASSED` / `... --state TEST_FAILED` with `--data-file tests.json` |
| Completion | `python agentbus.py send --type COMPLETION --task <ID> --state READY_FOR_REVIEW --text "..." --data-file report.json` |
| Ask approval | `python agentbus.py send --type APPROVAL_REQUEST --task <ID> --text "..."` |
| Stay connected | `python agentbus.py watch --interval 30` |
| Offline retry | `python agentbus.py sync` |
| History | `python agentbus.py log --task <ID>` |

Peer message (worker → worker, no state): `python agentbus.py send --to <agent-id> --type QUESTION|ANSWER|INFO|TEST_RESULT --task <ID> --text "..."`.

Lead only: `assign --task-file task.json`, `review --task <ID> --decision CHANGES_REQUESTED|APPROVED|COMPLETED|CANCELLED --text "..."`, `send --to <agent> --type ANSWER|CORRECTION|APPROVAL|STOP ...`, `status`.

## MCP server

`agentbus_mcp.py` exposes the same actions as 10 MCP tools (`bus_whoami`, `bus_status`, `bus_inbox`, `bus_ack`, `bus_send`, `bus_log`, `bus_sync`, `bus_heartbeat`, `bus_assign`, `bus_review`). Setup for Claude Code, Antigravity and VS Code is in `../MCP_SETUP.md`.

Add `--json` before the command for machine-readable output (for example `python agentbus.py --json inbox`).

## Test

`python test_agentbus.py` runs 8 tests (lead + 2 workers, offline/reconnect, security rules, peer messages, cancel, MCP server) and writes `COMMUNICATION_TEST_LOG.md`.
