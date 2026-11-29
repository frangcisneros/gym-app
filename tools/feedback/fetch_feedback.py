#!/usr/bin/env python3
"""Lee el feedback de la casilla y lo imprime como JSON.

  python tools/feedback/fetch_feedback.py            # todo lo nuevo (corrida diaria)
  python tools/feedback/fetch_feedback.py --trigger  # ¿hay que despertar al agente ya?
  python tools/feedback/fetch_feedback.py --selftest

Credenciales en tools/feedback/.env (EMAIL, APP_PASSWORD, OWNER_TOKEN) o en
GYMAPP_FEEDBACK_EMAIL / GYMAPP_FEEDBACK_PASSWORD / GYMAPP_OWNER_TOKEN.
No marca los mails como leídos: es sólo un lector.
"""
import email
import html
import imaplib
import json
import os
import re
import sys
from datetime import datetime, timedelta
from email import policy
from email.header import decode_header, make_header
from pathlib import Path

HERE = Path(__file__).resolve().parent
SEEN = HERE / "seen.json"
TRIGGERED = HERE / "triggered.json"
MAX_FETCH = 200
FOLDERS = ["INBOX", "[Gmail]/Spam"]
TRIGGER_KINDS = ("bug", "idea", "other", "owner-develop", "owner-discard")


def load_config():
    values = {}
    env_file = HERE / ".env"
    if env_file.exists():
        for line in env_file.read_text(encoding="utf-8").splitlines():
            if "=" in line and not line.lstrip().startswith("#"):
                key, value = line.split("=", 1)
                values[key.strip()] = value.strip()
    values["EMAIL"] = os.environ.get("GYMAPP_FEEDBACK_EMAIL") or values.get("EMAIL", "")
    values["APP_PASSWORD"] = os.environ.get("GYMAPP_FEEDBACK_PASSWORD") or values.get("APP_PASSWORD", "")
    values["OWNER_TOKEN"] = os.environ.get("GYMAPP_OWNER_TOKEN") or values.get("OWNER_TOKEN", "")
    return values


def body_text(message):
    if message.is_multipart():
        for part in message.walk():
            if part.get_content_type() == "text/plain":
                return part.get_content()
        for part in message.walk():
            if part.get_content_type() == "text/html":
                return re.sub(r"<[^>]+>", " ", part.get_content())
        return ""
    return message.get_content()


def parse_message(raw):
    message = email.message_from_bytes(raw, policy=policy.default)
    text = html.unescape(body_text(message) or "")
    match = re.search(r"\{.*\}", text, re.S)
    payload = {}
    if match:
        try:
            payload = json.loads(match.group(0))
        except ValueError:
            payload = {}
    return {
        "id": message.get("Message-ID", ""),
        "date": message.get("Date", ""),
        "subject": str(make_header(decode_header(message.get("Subject", "")))),
        "kind": payload.get("kind", ""),
        "message": payload.get("message", ""),
        "contact": payload.get("contact", ""),
        "ids": payload.get("ids", ""),
        "owner": payload.get("owner", ""),
        "version": payload.get("version", ""),
        "device": payload.get("device", ""),
        "android": payload.get("android", ""),
        "locale": payload.get("locale", ""),
    }


def fetch_all(days=30):
    config = load_config()
    if not config["EMAIL"] or not config["APP_PASSWORD"]:
        sys.exit("Faltan credenciales: completá tools/feedback/.env (EMAIL y APP_PASSWORD).")
    since = (datetime.now() - timedelta(days=days)).strftime("%d-%b-%Y")
    items = []
    with imaplib.IMAP4_SSL("imap.gmail.com") as imap:
        imap.login(config["EMAIL"], config["APP_PASSWORD"])
        for folder in FOLDERS:
            if imap.select('"' + folder + '"')[0] != "OK":
                continue
            _, data = imap.search(None, "SINCE", since)
            for message_id in data[0].split()[-MAX_FETCH:]:
                _, fetched = imap.fetch(message_id, "(BODY.PEEK[])")
                if fetched and fetched[0] is not None:
                    items.append(parse_message(fetched[0][1]))
    return config, items


def fetch_new():
    _, items = fetch_all()
    seen = json.loads(SEEN.read_text()) if SEEN.exists() else []
    new = [item for item in items if item["message"] and item["id"] not in seen]
    seen.extend(item["id"] for item in new)
    SEEN.write_text(json.dumps(seen[-2000:]))
    print(json.dumps(new, ensure_ascii=False, indent=2))


def trigger():
    """Dispara sólo por pedido del dueño: su feedback o una orden desde el panel."""
    config, items = fetch_all(days=3)
    done = json.loads(TRIGGERED.read_text()) if TRIGGERED.exists() else []
    owner_token = config["OWNER_TOKEN"]
    fired = []
    for item in items:
        if not item["id"] or item["id"] in done or item["kind"] not in TRIGGER_KINDS:
            continue
        if not owner_token or item["owner"] != owner_token:
            continue
        fired.append(item)
        done.append(item["id"])
    if fired:
        TRIGGERED.write_text(json.dumps(done[-2000:]))
    print(json.dumps({"trigger": bool(fired), "items": fired}, ensure_ascii=False, indent=2))


def selftest():
    raw = (
        b"Subject: GymApp bug: no guarda\r\n"
        b"Message-ID: <x@y>\r\n"
        b"Content-Type: text/plain; charset=utf-8\r\n\r\n"
        b"Kind\r\nbug\r\nMessage\r\nno guarda\r\n"
        b'Payload\r\n{"kind": "bug", "message": "no guarda", "version": "0.2.0 (200)"}\r\n'
    )
    item = parse_message(raw)
    assert item["kind"] == "bug", item
    assert item["message"] == "no guarda", item
    assert item["version"] == "0.2.0 (200)", item
    assert item["id"] == "<x@y>", item
    print("selftest ok")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    if "--selftest" in sys.argv:
        selftest()
    elif "--trigger" in sys.argv:
        trigger()
    else:
        fetch_new()
