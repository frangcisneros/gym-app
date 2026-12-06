#!/usr/bin/env python3
"""Lee el feedback de la casilla y lo imprime como JSON.

  python tools/feedback/fetch_feedback.py            # todo lo nuevo (corrida diaria)
  python tools/feedback/fetch_feedback.py --trigger  # ¿hay que despertar al agente ya?
  python tools/feedback/fetch_feedback.py --queue    # agrega feedback público a feedback/features.json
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
from email.utils import parsedate_to_datetime
from pathlib import Path
import tempfile
import urllib.error
import urllib.request

HERE = Path(__file__).resolve().parent
SEEN = HERE / "seen.json"
TRIGGERED = HERE / "triggered.json"
FEATURES = HERE.parent.parent / "feedback" / "features.json"
MAX_FETCH = 200
FOLDERS = ["INBOX", "[Gmail]/Spam"]
TRIGGER_KINDS = ("bug", "idea", "other", "owner-develop", "owner-discard")
PUBLIC_KINDS = ("bug", "idea", "other")
# shortcut: ignores emails before mailId tracking started (already queued manually)
QUEUE_START_DATE = "2026-12-01"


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


FLAT_FIELDS = ("kind", "message", "contact", "ids", "owner", "version", "device", "android", "locale", "usagestats", "subject", "from name")


FIELD_LINE = re.compile(r"^([A-Za-z][A-Za-z ]{0,20}?)\s*:\s*(.*)$")


def _parse_flat_fields(text):
    """Lee el cuerpo en texto plano. Hay dos formatos: "kind  : bug" (Web3Forms
    actual, valor en la misma línea) y "Kind\nbug" (formato viejo)."""
    fields = {}
    current_key = None
    buf = []

    def flush():
        if current_key is not None:
            fields[current_key] = "\n".join(buf).strip()

    for raw_line in text.splitlines():
        line = raw_line.strip()
        match = FIELD_LINE.match(line)
        if match:
            candidate = match.group(1).strip().lower()
            value = match.group(2).strip()
        else:
            candidate = line.lower().rstrip(":")
            value = None
        if candidate in FLAT_FIELDS and (value is not None or ":" not in line):
            flush()
            current_key = candidate
            buf = [value] if value else []
        elif current_key is not None:
            buf.append(raw_line.rstrip())
    flush()
    if fields.get("contact") == "-":
        fields["contact"] = ""
    return fields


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
    flat = _parse_flat_fields(text) if not payload else {}
    def get(k):
        return payload.get(k) or flat.get(k, "")
    return {
        "id": message.get("Message-ID", ""),
        "date": message.get("Date", ""),
        "subject": str(make_header(decode_header(message.get("Subject", "")))),
        "kind": get("kind"),
        "message": get("message"),
        "contact": get("contact"),
        "ids": get("ids"),
        "owner": get("owner"),
        "version": get("version"),
        "device": get("device"),
        "android": get("android"),
        "locale": get("locale"),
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


def _slugify(text, existing_ids):
    base = re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")[:48].strip("-") or "feedback"
    candidate, n = base, 2
    while candidate in existing_ids:
        candidate = f"{base}-{n}"
        n += 1
    return candidate


def _item_date(raw_date):
    try:
        return parsedate_to_datetime(raw_date).astimezone().strftime("%Y-%m-%d")
    except (TypeError, ValueError):
        return datetime.now().strftime("%Y-%m-%d")


def _create_github_issue(entry):
    token = os.environ.get("GH_TOKEN") or os.environ.get("GITHUB_TOKEN") or ""
    if not token:
        return None
    repo = os.environ.get("GITHUB_REPOSITORY") or "frangcisneros/gym-app"
    kind_label = "bug" if entry["type"] == "bug" else "enhancement"
    origin_label = "owner" if entry["from"] == "owner" else "community"
    payload = json.dumps({
        "title": f"{entry['type']}: {entry['text'][:90]}",
        "body": f"{entry['text']}\n\n- Origen: `{entry['from']}`\n- Fecha: `{entry['date']}`\n- ID cola: `{entry['id']}`",
        "labels": [kind_label, origin_label],
    }).encode("utf-8")
    req = urllib.request.Request(
        f"https://api.github.com/repos/{repo}/issues",
        data=payload,
        headers={
            "Authorization": f"Bearer {token}",
            "Accept": "application/vnd.github+json",
            "Content-Type": "application/json",
            "User-Agent": "gym-app-feedback-queue",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            created = json.loads(resp.read().decode("utf-8"))
            return {"issueNumber": created.get("number"), "issueUrl": created.get("html_url")}
    except urllib.error.URLError:
        return None


def enqueue_public(items=None, features_path=FEATURES, owner_token=None):
    if items is None:
        config, items = fetch_all(days=7)
        owner_token = config["OWNER_TOKEN"]
    elif owner_token is None:
        owner_token = load_config()["OWNER_TOKEN"]

    data = json.loads(features_path.read_text(encoding="utf-8")) if features_path.exists() else {"updated": "", "features": []}
    features = data.setdefault("features", [])
    known_mail_ids = {f.get("mailId") for f in features if f.get("mailId")}
    existing_ids = {f.get("id") for f in features if f.get("id")}
    added = []

    for item in items:
        if not item["id"] or not item["message"] or item["kind"] not in PUBLIC_KINDS:
            continue
        is_owner = bool(owner_token and item["owner"] == owner_token)
        if item["id"] in known_mail_ids:
            continue
        date_str = _item_date(item["date"])
        if date_str < QUEUE_START_DATE:
            continue
        fid = _slugify(item["message"], existing_ids)
        entry = {
            "id": fid,
            "type": "bug" if item["kind"] == "bug" else "idea",
            "text": item["message"].strip(),
            "from": "owner" if is_owner else "anon",
            "date": date_str,
            "status": "pending",
            "mailId": item["id"],
        }
        issue_info = _create_github_issue(entry)
        if issue_info:
            entry.update(issue_info)
        features.append(entry)
        existing_ids.add(fid)
        known_mail_ids.add(item["id"])
        added.append(entry)

    if added:
        data["updated"] = datetime.now().strftime("%Y-%m-%d")
        features_path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return added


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

    raw_flat = (
        b"Subject: GymApp bug: no ordena\r\n"
        b"Message-ID: <flat@y>\r\n"
        b"Content-Type: text/plain; charset=utf-8\r\n\r\n"
        b"Kind\r\nbug\r\nMessage\r\nno ordena\r\ncarrusel\r\n"
        b"Contact\r\n-\r\nVersion\r\n0.3.5 (305)\r\nDevice\r\nPixel 8\r\n"
    )
    raw_colon = (
        b"Subject: GymApp bug: teclado tapa\r\n"
        b"Message-ID: <colon@y>\r\n"
        b"Content-Type: text/plain; charset=utf-8\r\n\r\n"
        b"kind  : bug\r\n"
        b"message  : abre el teclado y tapa la\r\ninterfaz\r\n"
        b"contact  : -\r\n"
        b"version  : 0.3.6 (306)\r\n"
        b"owner  : own_tok\r\n"
        b"usageStats  : [level=full] sets=7/30\r\n"
        b"--- LOGS ---\r\n"
        b"12-04 20:04:19.009 | app_open\r\n"
    )
    colon_item = parse_message(raw_colon)
    assert colon_item["kind"] == "bug", colon_item
    assert colon_item["message"] == "abre el teclado y tapa la\ninterfaz", colon_item
    assert colon_item["contact"] == "", colon_item
    assert colon_item["version"] == "0.3.6 (306)", colon_item
    assert colon_item["owner"] == "own_tok", colon_item

    flat_item = parse_message(raw_flat)
    assert flat_item["kind"] == "bug", flat_item
    assert flat_item["message"] == "no ordena\ncarrusel", flat_item
    assert flat_item["contact"] == "", flat_item
    assert flat_item["version"] == "0.3.5 (305)", flat_item
    assert flat_item["device"] == "Pixel 8", flat_item

    with tempfile.TemporaryDirectory() as tmp:
        fpath = Path(tmp) / "features.json"
        sample = [
            {"id": "<old>", "date": "Mon, 30 Nov 2026 17:00:00 +0000", "kind": "idea", "message": "vieja", "owner": ""},
            {"id": "<own>", "date": "Tue, 01 Dec 2026 12:00:00 +0000", "kind": "idea", "message": "propia", "owner": "tok"},
            {"id": "<pub>", "date": "Tue, 01 Dec 2026 12:00:00 +0000", "kind": "idea", "message": "Nueva idea!", "owner": ""},
        ]
        added = enqueue_public(sample, features_path=fpath, owner_token="tok")
        assert len(added) == 2, added
        assert added[0]["from"] == "owner" and added[0]["id"] == "propia", added
        assert added[1]["from"] == "anon" and added[1]["id"] == "nueva-idea", added
        assert enqueue_public(sample, features_path=fpath, owner_token="tok") == []
    print("selftest ok")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    if "--selftest" in sys.argv:
        selftest()
    elif "--trigger" in sys.argv:
        trigger()
    elif "--queue" in sys.argv:
        print(json.dumps({"added": enqueue_public()}, ensure_ascii=False, indent=2))
    else:
        fetch_new()
