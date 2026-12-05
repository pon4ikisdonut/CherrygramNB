#!/usr/bin/env python3
"""
CherrygramNB Telegram Bot Publisher
Sends built APKs to https://t.me/CherrygramNB (-1004391377976)
and publishes update metadata for client in-app updater.
Supports both MTProto (via Telethon for large APK files >50MB) and standard Bot API.
"""

import sys
import os
import glob
import json
import time
import uuid
import html
import subprocess
import mimetypes
import urllib.request
import urllib.error
import urllib.parse
from datetime import datetime

DEFAULT_CHANNEL_ID = "-1004391377976"
PROJECT_DIR = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))

def load_env_file(filepath):
    config = {}
    if os.path.exists(filepath):
        with open(filepath, "r", encoding="utf-8", errors="ignore") as f:
            for line in f:
                line = line.strip()
                if line and not line.startswith("#") and "=" in line:
                    k, v = line.split("=", 1)
                    config[k.strip()] = v.strip().strip("\"'")
    return config

def get_gradle_properties():
    props_path = os.path.join(PROJECT_DIR, "gradle.properties")
    return load_env_file(props_path)

def send_telegram_request(token, method, data=None, headers=None):
    url = f"https://api.telegram.org/bot{token}/{method}"
    if headers is None:
        headers = {}
    req = urllib.request.Request(url, data=data, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=120) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        err_body = e.read().decode("utf-8", errors="ignore")
        return {"ok": False, "error_code": e.code, "description": err_body}
    except Exception as e:
        return {"ok": False, "description": str(e)}

def send_message(token, chat_id, text, parse_mode="HTML"):
    payload_dict = {
        "chat_id": chat_id,
        "text": text,
        "disable_web_page_preview": True
    }
    if parse_mode:
        payload_dict["parse_mode"] = parse_mode
    payload = json.dumps(payload_dict).encode("utf-8")
    return send_telegram_request(token, "sendMessage", data=payload, headers={"Content-Type": "application/json"})

def send_document_bot_api(token, chat_id, filepath, caption=None, parse_mode="HTML"):
    boundary = "----WebKitFormBoundary" + uuid.uuid4().hex
    filename = os.path.basename(filepath)
    content_type = mimetypes.guess_type(filepath)[0] or "application/vnd.android.package-archive"
    
    file_size = os.path.getsize(filepath)
    print(f"[*] Uploading {filename} ({file_size / (1024*1024):.2f} MB) via HTTP Bot API...")
    
    body = bytearray()
    
    def add_field(name, value):
        nonlocal body
        body.extend(f"--{boundary}\r\n".encode("utf-8"))
        body.extend(f'Content-Disposition: form-data; name="{name}"\r\n\r\n'.encode("utf-8"))
        body.extend(f"{value}\r\n".encode("utf-8"))
        
    add_field("chat_id", str(chat_id))
    if caption:
        add_field("caption", caption)
        if parse_mode:
            add_field("parse_mode", parse_mode)
        
    body.extend(f"--{boundary}\r\n".encode("utf-8"))
    body.extend(f'Content-Disposition: form-data; name="document"; filename="{filename}"\r\n'.encode("utf-8"))
    body.extend(f"Content-Type: {content_type}\r\n\r\n".encode("utf-8"))
    
    with open(filepath, "rb") as f:
        body.extend(f.read())
    body.extend(b"\r\n")
    body.extend(f"--{boundary}--\r\n".encode("utf-8"))
    
    headers = {
        "Content-Type": f"multipart/form-data; boundary={boundary}",
        "Content-Length": str(len(body))
    }
    
    return send_telegram_request(token, "sendDocument", data=body, headers=headers)

def resolve_telegram_target(token, chat_id):
    raw = str(chat_id).strip()
    if raw.startswith("@"):
        return raw, raw

    candidates = [raw]
    if raw.isdigit():
        candidates.append(f"-100{raw}")

    for candidate in candidates:
        res = send_telegram_request(
            token,
            f"getChat?chat_id={urllib.parse.quote(candidate)}"
        )
        if res.get("ok") and isinstance(res.get("result"), dict):
            chat = res["result"]
            resolved_id = str(chat.get("id", candidate))
            username = chat.get("username")
            if username:
                return f"@{username}", resolved_id
            return resolved_id, resolved_id

    return raw, raw


def send_document_telethon(api_id, api_hash, bot_token, chat_id, filepath, caption=None):
    from telethon.sync import TelegramClient
    session_name = f"/tmp/cg_bot_{uuid.uuid4().hex[:8]}" if os.name != "nt" else os.path.join(PROJECT_DIR, ".bot_upload.session")
    client = TelegramClient(session_name, int(api_id), api_hash)
    try:
        client.start(bot_token=bot_token)
        if isinstance(chat_id, str) and not chat_id.startswith("@"):
            try:
                target = int(chat_id)
            except ValueError:
                target = chat_id
        else:
            target = chat_id

        entity = client.get_entity(target)

        filename = os.path.basename(filepath)
        file_size = os.path.getsize(filepath)
        print(f"[*] Uploading {filename} ({file_size / (1024*1024):.2f} MB) via Telethon MTProto...")

        last_pct = [-1]
        def progress_callback(current, total):
            pct = int(current * 100 / total)
            if pct % 10 == 0 and pct != last_pct[0]:
                last_pct[0] = pct
                print(f"    Progress: {pct}% ({current / (1024*1024):.1f}/{total / (1024*1024):.1f} MB)")

        msg = client.send_file(
            entity,
            filepath,
            caption=caption,
            parse_mode="html",
            progress_callback=progress_callback
        )
        return {"ok": True, "result": {"message_id": msg.id}}
    except Exception as e:
        return {"ok": False, "description": str(e)}
    finally:
        try:
            client.disconnect()
        except Exception:
            pass
        if os.name == "nt" and os.path.exists(session_name):
            try:
                os.remove(session_name)
            except Exception:
                pass

def send_document(token, chat_id, filepath, caption=None, api_id=None, api_hash=None, bot_api_chat_id=None):
    # If Telethon is available and API credentials are provided, use MTProto (supports up to 2GB)
    if api_id and api_hash:
        try:
            import telethon
            return send_document_telethon(api_id, api_hash, token, chat_id, filepath, caption)
        except ImportError:
            print("[!] Telethon not installed, falling back to HTTP Bot API...")
        except Exception as e:
            print(f"[!] Telethon error: {e}, falling back to HTTP Bot API...")

    return send_document_bot_api(token, bot_api_chat_id or chat_id, filepath, caption)

def find_latest_apks(build_type="release"):
    pattern = os.path.join(PROJECT_DIR, "TMessagesProj_App", "build", "outputs", "apk", "afat", build_type, "*.apk")
    apks = glob.glob(pattern)
    if not apks:
        pattern2 = os.path.join(PROJECT_DIR, "TMessagesProj_App", "build", "outputs", "apk", "**", "*.apk")
        apks = glob.glob(pattern2, recursive=True)
    apks.sort(key=os.path.getmtime, reverse=True)
    return apks


def get_commit_changelog(max_chars=520):
    custom_notes = os.environ.get("RELEASE_NOTES", "").strip()
    if custom_notes:
        text = html.escape(custom_notes)
        return text[:max_chars - 3] + "..." if len(text) > max_chars else text

    before_sha = os.environ.get("GITHUB_BEFORE_SHA", "").strip()
    raw_log = ""
    if before_sha and set(before_sha) != {"0"}:
        try:
            raw_log = subprocess.check_output(
                ["git", "log", f"{before_sha}..HEAD", "--pretty=format:%h\x1f%s\x1f%b\x1e"],
                cwd=PROJECT_DIR,
                stderr=subprocess.DEVNULL,
                text=True,
                encoding="utf-8",
                errors="replace"
            ).strip()
        except Exception:
            raw_log = ""

    if not raw_log:
        try:
            raw_log = subprocess.check_output(
                ["git", "log", "-n", "8", "--pretty=format:%h\x1f%s\x1f%b\x1e"],
                cwd=PROJECT_DIR,
                stderr=subprocess.DEVNULL,
                text=True,
                encoding="utf-8",
                errors="replace"
            ).strip()
        except Exception:
            raw_log = ""

    entries = []
    for rec in raw_log.split("\x1e"):
        rec = rec.strip()
        if not rec:
            continue
        parts = rec.split("\x1f", 2)
        if len(parts) < 2:
            continue
        short_sha = parts[0].strip()
        subject = parts[1].strip()
        body = parts[2].strip() if len(parts) > 2 else ""
        if not subject or subject.startswith("Merge branch ") or subject.startswith("Merge remote-tracking branch "):
            continue
        entries.append((short_sha, subject, body))

    if not entries:
        return "• Обновление сборки CherrygramNB"

    lines = []
    # If single commit pushed and it has a multi-line body, include its body lines too
    if len(entries) == 1 and entries[0][2]:
        sha, subj, body = entries[0]
        lines.append(f"• <code>{html.escape(sha)}</code> {html.escape(subj)}")
        for bl in body.splitlines():
            bl = bl.strip()
            if bl:
                clean_bl = bl.lstrip("-•* ").strip()
                if clean_bl:
                    lines.append(f"  — {html.escape(clean_bl)}")
    else:
        for sha, subj, _ in entries[:6]:
            lines.append(f"• <code>{html.escape(sha)}</code> {html.escape(subj)}")

    result_lines = []
    total_len = 0
    for line in lines:
        add_len = len(line) + (1 if result_lines else 0)
        if total_len + add_len > max_chars:
            if not result_lines:
                result_lines.append(line[:max_chars - 3] + "...")
            break
        result_lines.append(line)
        total_len += add_len

    return "\n".join(result_lines)

def main():
    env_file = os.path.join(PROJECT_DIR, ".env")
    env = load_env_file(env_file)
    ci_env_file = os.path.join(PROJECT_DIR, "secrets_for_ci.env")
    ci_env = load_env_file(ci_env_file)
    props = get_gradle_properties()
    
    bot_token = (os.environ.get("TELEGRAM_BOT_TOKEN") or env.get("TELEGRAM_BOT_TOKEN") or ci_env.get("TELEGRAM_BOT_TOKEN") or env.get("BOT_TOKEN") or "").strip()
    chat_id = (os.environ.get("TELEGRAM_CHAT_ID") or env.get("TELEGRAM_CHAT_ID") or ci_env.get("TELEGRAM_CHAT_ID") or DEFAULT_CHANNEL_ID).strip()
    api_id = str(os.environ.get("TG_APP_ID") or env.get("TG_APP_ID") or ci_env.get("TG_APP_ID") or 27827667).strip()
    api_hash = (os.environ.get("TG_APP_HASH") or env.get("TG_APP_HASH") or ci_env.get("TG_APP_HASH") or "8f885d1bebe32da81c42677c42aed659").strip()
    
    if not bot_token:
        print("[-] Error: TELEGRAM_BOT_TOKEN is not set in .env or environment!")
        print("    Add TELEGRAM_BOT_TOKEN=your_bot_token to e:\\prjects\\CherrygramNB\\.env")
        sys.exit(1)
        
    cherry_version = props.get("APP_VERSION_NAME_CHERRY", "11.3.0")
    tg_version = props.get("APP_VERSION_NAME", "12.10.6")
    version_code = int(props.get("APP_VERSION_CODE", "7112"))
    is_beta = "--beta" in sys.argv or "beta" in sys.argv
    build_flavor = "Beta" if is_beta else "Release"
    
    print(f"[*] CherrygramNB Publisher initialized")
    print(f"    Version: {cherry_version} (TG {tg_version}), code {version_code}")
    print(f"    Target channel: {chat_id}")
    print(f"    Flavor: {build_flavor}")
    
    # Test bot connectivity
    me = send_telegram_request(bot_token, "getMe")
    if not me.get("ok"):
        print(f"[-] Bot token error: {me.get('description')}")
        sys.exit(1)
    print(f"[+] Bot connected: @{me['result'].get('username')}")

    telethon_target, bot_api_target = resolve_telegram_target(bot_token, chat_id)
    if telethon_target != chat_id:
        print(f"[*] Resolved target for Telethon: {telethon_target}")
    
    target_apks = []
    if len(sys.argv) > 1:
        for arg in sys.argv[1:]:
            if not arg.startswith("-") and arg != "beta" and arg != "release" and os.path.isfile(arg):
                target_apks.append(arg)
    
    if not target_apks:
        found = find_latest_apks("release")
        if is_beta:
            beta_apks = [a for a in found if "-beta" in os.path.basename(a).lower()]
            if beta_apks:
                target_apks = [beta_apks[0]]
            elif found:
                target_apks = [found[0]]
        else:
            rel_apks = [a for a in found if "-beta" not in os.path.basename(a).lower()]
            if rel_apks:
                target_apks = [rel_apks[0]]
            elif found:
                target_apks = [found[0]]
            
    if not target_apks:
        print("[-] No APKs found to upload! Please compile first.")
        sys.exit(1)
        
    failed_uploads = 0
    for apk_path in target_apks:
        filename = os.path.basename(apk_path)
        abi = "universal"
        if "arm64-v8a" in filename:
            abi = "arm64-v8a"
        elif "armeabi-v7a" in filename:
            abi = "armeabi-v7a"
        elif "x86_64" in filename:
            abi = "x86_64"
        elif "x86" in filename:
            abi = "x86"
            
        tag = "#updateBeta" if is_beta else "#updateRelease"
        changelog = get_commit_changelog(max_chars=520)
        caption = (
            f"🍒 <b>CherrygramNB v{cherry_version} {build_flavor}</b>\n\n"
            f"📦 <b>Файл:</b> <code>{html.escape(filename)}</code>\n"
            f"🔢 <b>Версия:</b> <code>{cherry_version}</code> (код: <code>{version_code}</code>)\n"
            f"📱 <b>Архитектура:</b> <code>{abi.capitalize()}</code>\n"
            f"⚡ <b>База:</b> Telegram v{tg_version}\n\n"
            f"📋 <b>Изменения:</b>\n"
            f"{changelog}\n\n"
            f"👤 <b>Автор форка:</b> @pon4ikisdonut\n"
            f"📢 <b>Канал:</b> @CherrygramNB\n\n"
            f"#CherrygramNB #{build_flavor} #Update {tag}"
        )
        if len(caption) > 1020:
            changelog = get_commit_changelog(max_chars=max(120, 520 - (len(caption) - 1000)))
            caption = (
                f"🍒 <b>CherrygramNB v{cherry_version} {build_flavor}</b>\n\n"
                f"📦 <b>Файл:</b> <code>{html.escape(filename)}</code>\n"
                f"🔢 <b>Версия:</b> <code>{cherry_version}</code> (код: <code>{version_code}</code>)\n"
                f"📱 <b>Архитектура:</b> <code>{abi.capitalize()}</code>\n"
                f"⚡ <b>База:</b> Telegram v{tg_version}\n\n"
                f"📋 <b>Изменения:</b>\n"
                f"{changelog}\n\n"
                f"👤 <b>Автор форка:</b> @pon4ikisdonut\n"
                f"📢 <b>Канал:</b> @CherrygramNB\n\n"
                f"#CherrygramNB #{build_flavor} #Update {tag}"
            )
        
        print(f"[*] Sending {filename} to {telethon_target}...")
        resp = send_document(bot_token, telethon_target, apk_path, caption=caption, api_id=api_id, api_hash=api_hash, bot_api_chat_id=bot_api_target)
        
        if not resp.get("ok"):
            print(f"[-] Failed to upload {filename}: {resp.get('description')}")
            failed_uploads += 1
            continue
            
        msg_id = resp["result"]["message_id"]
        print(f"[+] APK and update notification published in a single post! Message ID: {msg_id}")

    if failed_uploads > 0:
        sys.exit(1)

if __name__ == "__main__":
    main()
