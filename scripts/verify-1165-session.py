"""Check a disposable 1.16.5 driver run after the game exits."""

import argparse
import json
from pathlib import Path


def require(condition, message):
    if not condition:
        raise ValueError(message)


def events(runtime, side):
    directory = runtime / "logs" / "ae2-crafting"
    logs = sorted(directory.glob(f"debug-*-{side}-*.jsonl"), key=lambda path: path.stat().st_mtime_ns)
    require(logs, f"Missing {side} debug session in {directory}")
    session = logs[-1].name.rsplit("-", 1)[0]
    records = [
        json.loads(line)
        for log in sorted(directory.glob(session + "-*.jsonl"))
        for line in log.read_text(encoding="utf-8").splitlines()
    ]
    require(records and records[-1]["event"] == "session_closed", f"Unfinished {side} session")
    require(all(r["side"] == side and r["schema"] == 1 for r in records), "Mixed debug sessions")
    require(not any(r["event"] in {"exception", "dropped", "writer_disabled"} for r in records),
            f"Unexpected {side} diagnostics")
    return records


def verify(client, server, console, server_console=None, optional=None):
    client_events = events(client, "client")
    server_events = events(server or client, "server")
    for records in (client_events, server_events):
        installed = {r["resource"].split("/")[1] for r in records
                     if r["event"] == "startup" and r["outcome"] == "available"}
        expected = {"ae2craftingcore", "ae2craftingtime", "ae2craftingguide",
                    "ae2issuesmonitor", "ae2craftingdebug", "appliedenergistics2"}
        if optional == "fabric":
            expected.update({"ae2wtlib", "cloth-config2", "fabric"})
        if optional == "forge":
            expected.update({"jei", "aeinfinitybooster", "advancedperipherals", "computercraft", "forge"})
        require(expected <= installed, f"Missing startup records for {sorted(expected - installed)}")
    jobs = {}
    for record in server_events:
        if record["event"] in {"job_started", "incident_opened", "incident_resolved", "job_finished"}:
            jobs.setdefault(record["correlation"], []).append(record["event"])
    server_log = server_console or (server / "logs" / "latest.log" if server else console)
    server_text = server_log.read_text(encoding="utf-8", errors="replace")
    expected = [
        ["job_started", "job_finished"],
        ["job_started", "incident_opened", "incident_resolved", "job_finished"],
        ["job_started", "job_finished"],
    ]
    if "FIXTURE changed busy CPU" in server_text:
        expected.append(["job_started", "job_finished"])
    require(list(jobs.values()) == expected, f"Incorrect incident or job transitions {jobs}")
    for marker in ("external CPU API", "provider located", "provider view", "accuracy predicted="):
        require("FIXTURE " + marker in server_text, f"Missing server check {marker}")
    text = console.read_text(encoding="utf-8", errors="replace")
    require("FIXTURE crash context" in server_text, "Missing crash report context")
    require("FIXTURE first dispatch" in server_text, "Waiting did not clear")
    if optional == "forge":
        require("FIXTURE ME Bridge queried network" in server_text and
                "FIXTURE wireless card filter" in server_text, "Missing Forge addon actions")
    if optional == "fabric":
        require("FIXTURE saved wireless booster" in server_text, "Missing wireless booster check")
    if "FIXTURE reset plan" in server_text:
        require("FIXTURE reset confirmed" in server_text, "History reset was not confirmed")
    else:
        require("FIXTURE exact match suppressed variant" in server_text, "Missing exact-match check")
        require("FIXTURE recurrent ingredient" in server_text, "Missing recipe loop check")
        require("FIXTURE storage recovered" in server_text, "Missing CPU return check")
        require("FIXTURE terminal estimate " in text, "Missing learned terminal estimate")
    for kind in ("display", "control"):
        require(any(r["event"] == kind and r.get("correlation") in jobs for r in client_events),
                f"No client {kind} linked to a server job")
    require(any(r["event"] == "guide_chapter" for r in client_events), "No guide visit")
    require(any(r["event"] == "suspension" and r.get("correlation") in jobs
                for r in server_events), "No suspension linked to a server job")
    require(any(r["event"] == "monitor_highlight" and r["outcome"] == "accepted"
                for r in server_events), "No accepted monitor highlight")
    for marker in ("sorted status", "sorted plan", "resumed", "settings open", "server settings",
                   "guide open", "monitor open", "PASS client" if server else "PASS"):
        require("FIXTURE " + marker in text, f"Missing fixture check {marker}")
    require("AssertionError" not in text and "Unreported exception" not in text,
            "Exception in client session")
    print(f"Verified {client.name}, {len(jobs)} completed jobs and one recovered incident")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("client", type=Path)
    parser.add_argument("--server", type=Path, help="Dedicated server runtime for a loopback run")
    parser.add_argument("--console", type=Path, help="Client console log, defaults to CLIENT/console.log")
    parser.add_argument("--server-console", type=Path, help="Dedicated server console log")
    parser.add_argument("--optional", choices=["forge", "fabric"], help="Require the optional mod set on both sides")
    args = parser.parse_args()
    verify(args.client, args.server, args.console or args.client / "console.log", args.server_console, args.optional)
