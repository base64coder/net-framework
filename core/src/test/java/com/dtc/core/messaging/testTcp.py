import socket, struct

def send_tcp(text: str, host="127.0.0.1", port=9999):
    body = b"\x02" + text.encode("utf-8")          # 类型 + 数据
    frame = struct.pack(">I", len(body)) + body   # 4 字节长度 + 载荷
    s = socket.create_connection((host, port))
    print("recv welcome:", recv_frame(s))          # 先读欢迎消息
    s.sendall(frame)
    print("recv reply:", recv_frame(s))
    s.close()

def recv_frame(s):
    hdr = s.recv(4)
    if len(hdr) < 4:
        return None
    n = struct.unpack(">I", hdr)[0]
    payload = s.recv(n)
    msg_type = payload[0]
    data = payload[1:].decode("utf-8", errors="replace")
    return f"type=0x{msg_type:02x}, body={data!r}"

# 逐个测试
for cmd in ["hello", "ping", "login:bob", "anything"]:
    print("---", cmd)
    send_tcp(cmd)