import base64
import hashlib
import hmac
import json
import threading
import unittest
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer

from token_server import (
    DEFAULT_API_KEY,
    DEFAULT_API_SECRET,
    TokenRequestHandler,
    create_livekit_token,
    resolve_ws_url,
)


def _b64url_decode(segment: str) -> bytes:
    padding = "=" * ((4 - len(segment) % 4) % 4)
    return base64.urlsafe_b64decode(segment + padding)


class TokenServerTest(unittest.TestCase):
    def test_create_livekit_token_has_valid_hs256_signature_and_claims(self):
        token = create_livekit_token(
            room_name="rakshak-101",
            participant_identity="alice",
            participant_name="Alice",
            now_seconds=1_700_000_000,
        )
        parts = token.split(".")
        self.assertEqual(len(parts), 3)

        header = json.loads(_b64url_decode(parts[0]))
        payload = json.loads(_b64url_decode(parts[1]))
        expected_sig = hmac.new(
            DEFAULT_API_SECRET.encode("utf-8"),
            f"{parts[0]}.{parts[1]}".encode("ascii"),
            hashlib.sha256,
        ).digest()

        self.assertEqual(header, {"alg": "HS256", "typ": "JWT"})
        self.assertEqual(_b64url_decode(parts[2]), expected_sig)
        self.assertEqual(payload["iss"], DEFAULT_API_KEY)
        self.assertEqual(payload["sub"], "alice")
        self.assertEqual(payload["name"], "Alice")
        self.assertEqual(payload["video"]["room"], "rakshak-101")
        self.assertTrue(payload["video"]["roomJoin"])
        self.assertTrue(payload["video"]["canPublish"])
        self.assertTrue(payload["video"]["canSubscribe"])

    def test_http_endpoints_health_and_token(self):
        server = ThreadingHTTPServer(("127.0.0.1", 0), TokenRequestHandler)
        port = server.server_address[1]
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            with urllib.request.urlopen(f"http://127.0.0.1:{port}/health") as resp:
                self.assertEqual(resp.status, 200)
                health = json.loads(resp.read().decode("utf-8"))
                self.assertEqual(health["status"], "ok")

            req = urllib.request.Request(
                f"http://127.0.0.1:{port}/token",
                data=json.dumps(
                    {"roomName": "room-55", "participantName": "Shreyansh"}
                ).encode("utf-8"),
                headers={"Content-Type": "application/json"},
                method="POST",
            )
            with urllib.request.urlopen(req) as resp:
                self.assertEqual(resp.status, 200)
                body = json.loads(resp.read().decode("utf-8"))
                self.assertIn("token", body)
                self.assertEqual(body["roomName"], "room-55")
                self.assertEqual(body["participantIdentity"], "Shreyansh")

            bad_req = urllib.request.Request(
                f"http://127.0.0.1:{port}/token",
                data=json.dumps({"roomName": "", "participantName": "Shreyansh"}).encode(
                    "utf-8"
                ),
                headers={"Content-Type": "application/json"},
                method="POST",
            )
            with self.assertRaises(urllib.error.HTTPError) as ctx:
                urllib.request.urlopen(bad_req)
            self.assertEqual(ctx.exception.code, 400)
        finally:
            server.shutdown()
            server.server_close()

    def test_resolve_ws_url_adapts_host_for_lan_and_emulator(self):
        self.assertEqual(resolve_ws_url("192.168.1.5:8080"), "ws://192.168.1.5:7880")
        self.assertEqual(resolve_ws_url("10.0.2.2:8080"), "ws://10.0.2.2:7880")
        self.assertEqual(resolve_ws_url(None), "ws://10.0.2.2:7880")


if __name__ == "__main__":
    unittest.main()
