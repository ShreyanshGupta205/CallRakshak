#!/usr/bin/env python3
"""
Lightweight local LiveKit access-token server for CallRakshak development.
Uses only Python standard library modules (no cloud dependencies).
"""

import base64
import hashlib
import hmac
import json
import os
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any, Dict


DEFAULT_API_KEY = os.environ.get("LIVEKIT_API_KEY", "devkey")
DEFAULT_API_SECRET = os.environ.get(
    "LIVEKIT_API_SECRET", "devsecret_callrakshak_local_only_32chars"
)
DEFAULT_WS_URL = os.environ.get("LIVEKIT_WS_URL", "ws://10.0.2.2:7880")
DEFAULT_LIVEKIT_PORT = int(os.environ.get("LIVEKIT_PORT", "7880"))
DEFAULT_HOST = os.environ.get("TOKEN_SERVER_HOST", "0.0.0.0")
DEFAULT_PORT = int(os.environ.get("TOKEN_SERVER_PORT", "8080"))


def resolve_ws_url(host_header: str | None) -> str:
    """
    Resolve WebSocket URL dynamically from the incoming HTTP Host header so
    Android Emulators (10.0.2.2) and physical phones on LAN Wi-Fi receive a
    reachable LiveKit ws:// URL automatically unless explicitly pinned to wss://.
    """
    explicit = os.environ.get("LIVEKIT_WS_URL", "").strip()
    if explicit.startswith("wss://"):
        return explicit
    if host_header:
        host_only = host_header.split(":", 1)[0].strip()
        if host_only and host_only not in ("0.0.0.0",):
            return f"ws://{host_only}:{DEFAULT_LIVEKIT_PORT}"
    return explicit or DEFAULT_WS_URL


def _b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def create_livekit_token(
    room_name: str,
    participant_identity: str,
    participant_name: str | None = None,
    api_key: str = DEFAULT_API_KEY,
    api_secret: str = DEFAULT_API_SECRET,
    ttl_seconds: int = 3600,
    now_seconds: int | None = None,
) -> str:
    if not room_name or not room_name.strip():
        raise ValueError("roomName is required")
    if not participant_identity or not participant_identity.strip():
        raise ValueError("participantName is required")

    now = int(now_seconds if now_seconds is not None else time.time())
    header = {"alg": "HS256", "typ": "JWT"}
    payload: Dict[str, Any] = {
        "iss": api_key,
        "sub": participant_identity.strip(),
        "name": (participant_name or participant_identity).strip(),
        "nbf": now - 10,
        "exp": now + ttl_seconds,
        "video": {
            "roomJoin": True,
            "room": room_name.strip(),
            "canPublish": True,
            "canSubscribe": True,
            "canPublishData": True,
        },
    }

    header_b64 = _b64url(json.dumps(header, separators=(",", ":")).encode("utf-8"))
    payload_b64 = _b64url(json.dumps(payload, separators=(",", ":")).encode("utf-8"))
    signing_input = f"{header_b64}.{payload_b64}".encode("ascii")
    sig = hmac.new(api_secret.encode("utf-8"), signing_input, hashlib.sha256).digest()
    return f"{header_b64}.{payload_b64}.{_b64url(sig)}"


class TokenRequestHandler(BaseHTTPRequestHandler):
    def _send_json(self, status_code: int, body: Dict[str, Any]) -> None:
        raw = json.dumps(body).encode("utf-8")
        self.send_response(status_code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self) -> None:
        if self.path == "/health":
            self._send_json(200, {"status": "ok", "service": "callrakshak-token-server"})
        else:
            self._send_json(404, {"error": "Not found"})

    def do_POST(self) -> None:
        if self.path != "/token":
            self._send_json(404, {"error": "Not found"})
            return
        try:
            content_length = int(self.headers.get("Content-Length", "0"))
            raw_body = self.rfile.read(content_length)
            data = json.loads(raw_body.decode("utf-8"))
            room_name = data.get("roomName", "")
            participant_name = data.get("participantName", "")
            participant_identity = data.get("participantIdentity", participant_name)
            token = create_livekit_token(
                room_name=room_name,
                participant_identity=participant_identity,
                participant_name=participant_name,
            )
            ws_url = resolve_ws_url(self.headers.get("Host"))
            self._send_json(
                200,
                {
                    "token": token,
                    "wsUrl": ws_url,
                    "roomName": room_name.strip(),
                    "participantIdentity": participant_identity.strip(),
                },
            )
        except ValueError as exc:
            self._send_json(400, {"error": str(exc)})
        except Exception as exc:
            self._send_json(500, {"error": f"Token generation failed: {exc}"})

    def log_message(self, format: str, *args: Any) -> None:
        # Keep logs concise during automated tests
        pass


def main() -> None:
    server = ThreadingHTTPServer((DEFAULT_HOST, DEFAULT_PORT), TokenRequestHandler)
    print(f"CallRakshak LiveKit token server listening on http://{DEFAULT_HOST}:{DEFAULT_PORT}")
    server.serve_forever()


if __name__ == "__main__":
    main()
