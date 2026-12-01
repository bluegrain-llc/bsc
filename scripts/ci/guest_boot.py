"""Wait for a disposable guest within one deadline, including slow adb probes."""
import shutil
import subprocess
import time


def wait_for_boot(adb, serial, process, folder, timeout=300):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise RuntimeError('Disposable emulator exited during boot; free disk bytes: '
                + str(shutil.disk_usage(folder).free) + '\n'
                + (folder / 'emulator.log').read_text(errors='replace')[-12000:])
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            break
        try:
            result = subprocess.run([str(adb), '-s', serial, 'shell', 'getprop', 'sys.boot_completed'],
                capture_output=True, text=True, timeout=min(15, remaining))
        except subprocess.TimeoutExpired:
            # adbd can stall while Android boots. This does not restart the guest or any test.
            pass
        else:
            if result.returncode == 0 and result.stdout.strip() == '1':
                return
        time.sleep(min(2, max(0, deadline - time.monotonic())))
    raise RuntimeError('Emulator boot timed out.')
