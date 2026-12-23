"""Simulated Hue Bridge for tests: HTTPS API, with DTLS received through openssl.
Usage: fake_bridge.py HTTPS_PORT DTLS_PORT WORK_DIR. The first pairing attempt fails, as if the button had not been pressed."""
import atexit, json, signal, ssl, subprocess, sys
from http.server import BaseHTTPRequestHandler, HTTPServer
port, dport, d = int(sys.argv[1]), sys.argv[2], sys.argv[3]
AREA, CK = "1a8d99cc-967b-44f2-9202-43f976c0fa6b", "00112233445566778899AABBCCDDEEFF"
st = {"status": "inactive", "pair": 0}
subprocess.run(["openssl","req","-x509","-newkey","rsa:2048","-nodes","-days","2","-subj","/CN=fake","-keyout",d+"/k.pem","-out",d+"/c.pem"],check=True,stderr=subprocess.DEVNULL)
dtls = subprocess.Popen(["openssl","s_server","-dtls1_2","-accept",dport,"-nocert","-psk_identity","app-id-1","-psk",CK,"-cipher","PSK-AES128-GCM-SHA256","-quiet"],
                 stdin=subprocess.PIPE,stdout=open(d+"/stream.bin","wb"),stderr=open(d+"/dtls.log","wb"))
atexit.register(dtls.kill)
signal.signal(signal.SIGTERM, lambda *a: sys.exit(0))
class H(BaseHTTPRequestHandler):
    def out(self, code, obj, hdr={}):
        b = json.dumps(obj).encode(); self.send_response(code)
        for k, v in hdr.items(): self.send_header(k, v)
        self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)
    def body(self): return json.loads(self.rfile.read(int(self.headers["Content-Length"])))
    def auth(self):
        if self.headers.get("hue-application-key") == "user-1": return True
        self.out(403, {"errors": []}); return False
    def do_POST(self):
        assert self.path == "/api" and self.body()["generateclientkey"]
        st["pair"] += 1
        self.out(200, [{"error": {"type": 101, "description": "link button not pressed"}}] if st["pair"] == 1
                 else [{"success": {"username": "user-1", "clientkey": CK}}])
    def do_GET(self):
        if not self.auth(): return
        if self.path == "/auth/v1": return self.out(200, {}, {"hue-application-id": "app-id-1"})
        pos = [(-1, 1, 0), (1, 1, 0)]
        self.out(200, {"errors": [], "data": [{"id": AREA, "metadata": {"name": "TV"}, "status": st["status"],
            "channels": [{"channel_id": i, "position": {"x": x, "y": y, "z": z}, "members": []} for i, (x, y, z) in enumerate(pos)]}]})
    def do_PUT(self):
        if not self.auth(): return
        st["status"] = "active" if self.body()["action"] == "start" else "inactive"
        self.out(200, {"errors": [], "data": []})
    def log_message(self, *a): pass
s = HTTPServer(("127.0.0.1", port), H)
c = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); c.load_cert_chain(d+"/c.pem", d+"/k.pem")
s.socket = c.wrap_socket(s.socket, server_side=True)
print("ready", flush=True); s.serve_forever()
