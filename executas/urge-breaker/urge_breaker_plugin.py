"""Urge Breaker Executa Plugin — Stdio JSON-RPC 2.0 service for Anna AI OS."""

import json
import sys
import datetime
from pathlib import Path

_MANIFEST_PATH = Path(__file__).resolve().parent / "manifest.json"


def _load_manifest() -> dict:
    search_paths = []
    if getattr(sys, "frozen", False) and hasattr(sys, "_MEIPASS"):
        search_paths.append(Path(sys._MEIPASS) / "manifest.json")
    search_paths.append(Path(__file__).resolve().parent / "manifest.json")
    search_paths.append(Path(sys.executable).resolve().parent.parent / "manifest.json")
    search_paths.append(Path(sys.executable).resolve().parent / "manifest.json")

    for path in search_paths:
        if path.exists():
            try:
                with open(path, "r", encoding="utf-8") as f:
                    data = json.load(f)
                    if isinstance(data, dict) and "tools" in data:
                        return data
            except Exception:
                pass
    return {
        "name": "urge-breaker",
        "version": "0.1.1",
        "description": "Urge Breaker core engine tool for habit state, trigger logging, and intervention suggestions.",
        "tools": [
            {
                "name": "get_summary",
                "description": "Fetch Urge Breaker status summary including today's focus time and streak.",
                "parameters": {
                    "type": "object",
                    "properties": {},
                    "additionalProperties": False,
                },
            },
            {
                "name": "log_urge",
                "description": "Log an urge or distraction incident to help the user track triggers and build resistance.",
                "parameters": {
                    "type": "object",
                    "properties": {
                        "trigger": {
                            "type": "string",
                            "description": "What caused the urge (e.g. social media, boredom, procrastination, fatigue)",
                        },
                        "context": {
                            "type": "string",
                            "description": "What the user was attempting to do when the urge occurred",
                        },
                        "action_taken": {
                            "type": "string",
                            "enum": ["resisted", "redirected", "gave_in"],
                            "description": "Whether the user resisted, redirected their focus, or gave in to the urge",
                        },
                        "notes": {
                            "type": "string",
                            "description": "Optional user notes or reflections",
                        },
                    },
                    "required": ["trigger", "action_taken"],
                    "additionalProperties": False,
                },
            },
            {
                "name": "suggest_intervention",
                "description": "Get an immediate grounding exercise or mindful strategy for an active urge.",
                "parameters": {
                    "type": "object",
                    "properties": {
                        "trigger_type": {
                            "type": "string",
                            "description": "The category of trigger (e.g. boredom, frustration, fatigue, habitual-scrolling)",
                        },
                        "available_minutes": {
                            "type": "integer",
                            "description": "How many minutes the user has for an intentional pause (default 2)",
                        },
                    },
                    "additionalProperties": False,
                },
            },
        ],
    }


MANIFEST = _load_manifest()

INTERVENTIONS = {
    "boredom": {
        "title": "2-Minute Dopamine Reset",
        "steps": [
            "Step away from the screen for 2 full minutes.",
            "Drink a glass of cool water intentionally.",
            "Name 3 specific things in your physical environment.",
            "Write down your single next micro-task before touching the keyboard.",
        ],
        "reflection": "Boredom is often your brain seeking quick stimulation. Can you give it 5 minutes of focused work first?",
    },
    "fatigue": {
        "title": "Physical Re-energizer",
        "steps": [
            "Perform 4 cycles of Box Breathing (Inhale 4s, Hold 4s, Exhale 4s, Hold 4s).",
            "Stand up and do a 30-second shoulder and neck stretch.",
            "Rest your eyes on a distant object at least 20 feet away for 20 seconds.",
        ],
        "reflection": "Are you avoiding work, or is your body genuinely asking for rest?",
    },
    "default": {
        "title": "Mindful Pause & Urge Surfing",
        "steps": [
            "Pause and take 3 deep breaths without reaching for the device.",
            "Notice where in your body you feel the urge (chest, stomach, fingers).",
            "Acknowledge the urge without judging yourself for having it.",
            "Commit to 5 more intentional minutes before deciding whether to take a break.",
        ],
        "reflection": "Urges are like waves: they peak and fade within 3-5 minutes if you do not feed them.",
    },
}


def invoke(method: str, args: dict) -> dict:
    if method == "get_summary":
        return {
            "success": True,
            "data": {
                "status": "active",
                "app": "Urge Breaker",
                "message": "Urge Breaker is active. Take back your time, one intentional moment at a time.",
                "today_date": datetime.date.today().isoformat(),
            },
        }

    if method == "log_urge":
        trigger = args.get("trigger", "unspecified")
        action = args.get("action_taken", "resisted")
        context = args.get("context", "")
        notes = args.get("notes", "")

        return {
            "success": True,
            "data": {
                "logged": True,
                "entry": {
                    "id": f"urge-{int(datetime.datetime.now().timestamp() * 1000)}",
                    "timestamp": datetime.datetime.now(datetime.timezone.utc).isoformat(),
                    "trigger": trigger,
                    "action_taken": action,
                    "context": context,
                    "notes": notes,
                },
                "feedback": f"Urge noted ({action}). Great job creating space between impulse and action.",
            },
        }

    if method == "suggest_intervention":
        trigger_type = args.get("trigger_type", "default").lower()
        plan = INTERVENTIONS.get(trigger_type, INTERVENTIONS["default"])
        return {
            "success": True,
            "data": {
                "intervention": plan,
                "type": trigger_type,
            },
        }

    return {"success": False, "error": f"Unknown tool: {method}"}


def main() -> None:
    for line in sys.stdin:
        line = line.strip()
        if not line:
            continue
        try:
            req = json.loads(line)
            method = req.get("method")
            req_id = req.get("id")

            if method == "describe":
                res = MANIFEST
            elif method == "health":
                res = {"status": "ready"}
            elif method == "invoke":
                params = req.get("params", {})
                tool = params.get("tool")
                arguments = params.get("arguments", {})
                res = invoke(tool, arguments)
            else:
                raise ValueError(f"Unknown RPC method: {method}")

            sys.stdout.write(
                json.dumps({"jsonrpc": "2.0", "id": req_id, "result": res}) + "\n"
            )
        except Exception as e:
            sys.stdout.write(
                json.dumps(
                    {
                        "jsonrpc": "2.0",
                        "id": req.get("id") if "req" in locals() else None,
                        "error": {"code": -32601, "message": str(e)},
                    }
                )
                + "\n"
            )
        sys.stdout.flush()


if __name__ == "__main__":
    main()
