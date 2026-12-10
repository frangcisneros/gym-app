"""Lector persistente de la jerarquia por AndroidX UiAutomator (DumpServerTest)."""

from __future__ import annotations

import socket
import subprocess
import time
from pathlib import Path

FAST_DUMP_DEVICE_PORT = 7878


class FastDumper:
    """Una sola conexion de accesibilidad y muchas lecturas.

    El APK de test expone un socket en el dispositivo; cada dump reusa el proceso y la
    UiAutomation en vez de arrancar el `uiautomator` CLI (2.3 s) por lectura.
    """

    def __init__(self, adb, test_apk: Path, host_port: int = FAST_DUMP_DEVICE_PORT) -> None:
        self.adb = adb
        self.test_apk = Path(test_apk)
        self.host_port = host_port
        self.proc: subprocess.Popen | None = None
        self.last_ms: int | None = None
        self.total_ms = 0
        self.count = 0

    def start(self) -> None:
        if not self.test_apk.is_file():
            raise RuntimeError(
                f"Falta el APK de test {self.test_apk}; corre :app:assembleProdDebugAndroidTest"
            )
        res = self.adb._run(["install", "-r", "-t", str(self.test_apk)], check=False)
        if "Success" not in (res.stdout or ""):
            raise RuntimeError(f"adb install del APK de test fallo: {res.stdout} {res.stderr}")
        self.adb._run(
            ["forward", f"tcp:{self.host_port}", f"tcp:{FAST_DUMP_DEVICE_PORT}"], check=False
        )
        cmd = [self.adb.adb_bin]
        if self.adb.serial:
            cmd += ["-s", self.adb.serial]
        cmd += [
            "shell", "am", "instrument", "-w", "-r",
            "-e", "class", "com.gymapp.DumpServerTest#serveDumps",
            "com.gymapp.test/androidx.test.runner.AndroidJUnitRunner",
        ]
        self.proc = subprocess.Popen(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        deadline = time.monotonic() + 30.0
        last_err: Exception | None = None
        while time.monotonic() < deadline:
            try:
                self.dump()  # calienta la instrumentacion
                return
            except OSError as exc:
                last_err = exc
                time.sleep(0.4)
        raise RuntimeError(f"No se pudo conectar al DumpServer AndroidX: {last_err}")

    def _read(self, sock: socket.socket) -> str:
        header = b""
        while not header.endswith(b"\n"):
            chunk = sock.recv(1)
            if not chunk:
                raise RuntimeError("DumpServer cerro la conexion")
            header += chunk
        parts = header.decode("utf-8", "replace").split()
        if len(parts) < 3 or parts[0] != "OK":
            raise RuntimeError(f"Header invalido del DumpServer: {header!r}")
        self.last_ms = int(parts[1])
        size = int(parts[2])
        data = b""
        while len(data) < size:
            chunk = sock.recv(min(65536, size - len(data)))
            if not chunk:
                raise RuntimeError("DumpServer corto el XML")
            data += chunk
        self.total_ms += self.last_ms
        self.count += 1
        return data.decode("utf-8", "replace")

    def dump(self) -> str:
        sock = socket.create_connection(("127.0.0.1", self.host_port), timeout=20)
        try:
            sock.sendall(b"dump\n")
            return self._read(sock)
        finally:
            sock.close()

    def stop(self) -> None:
        try:
            sock = socket.create_connection(("127.0.0.1", self.host_port), timeout=2)
            sock.sendall(b"quit\n")
            sock.close()
        except OSError:
            pass
        if self.proc is not None:
            try:
                self.proc.terminate()
            except OSError:
                pass
        self.adb._run(["forward", "--remove", f"tcp:{self.host_port}"], check=False)