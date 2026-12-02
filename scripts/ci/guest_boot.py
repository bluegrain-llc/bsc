"""Wait for a disposable guest within one deadline, including slow adb probes."""
import shutil
import subprocess
import time


class BootError(RuntimeError):
    """Only pre-installation guest startup failures may receive a fresh attempt."""


def diagnostics(folder):
    return (' Free disk bytes: ' + str(shutil.disk_usage(folder).free) + '\n'
            + (folder / 'emulator.log').read_text(errors='replace')[-12000:])


def wait_for_boot(adb, serial, process, folder, timeout=300):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise BootError('Disposable emulator exited during boot.' + diagnostics(folder))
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
    raise BootError('Emulator boot timed out.' + diagnostics(folder))


def stop_failed_boot(adb, serial, process):
    try:
        subprocess.run([str(adb), '-s', serial, 'emu', 'kill'], capture_output=True, timeout=10)
    except subprocess.TimeoutExpired:
        pass
    try:
        process.wait(timeout=10)
    except subprocess.TimeoutExpired:
        process.kill()
        process.wait(timeout=10)
    deadline = time.monotonic() + 15
    while True:
        result = subprocess.run([str(adb), 'devices'], capture_output=True, text=True, timeout=10, check=True)
        if serial not in result.stdout.split():
            return
        if time.monotonic() >= deadline:
            raise RuntimeError('Failed boot transport did not disappear; refusing a replacement guest.')
        time.sleep(0.5)


def start_guest(command, adb, serial, folder, env, timeout=300, *, wipe_data=True):
    """Boot at most twice within one deadline, before returning a guest to any test."""
    deadline = time.monotonic() + timeout
    for attempt in range(2):
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise BootError('Guest startup deadline expired before another attempt.')
        with (folder / 'emulator.log').open('w') as log:
            process = subprocess.Popen([*command, *(['-wipe-data'] if wipe_data or attempt else [])],
                                       env=env, stdout=log, stderr=log)
        try:
            wait_for_boot(adb, serial, process, folder, min(120, remaining) if attempt == 0 else remaining)
            return process
        except BootError as error:
            stop_failed_boot(adb, serial, process)
            shutil.copyfile(folder / 'emulator.log', folder / f'emulator-attempt-{attempt + 1}.log')
            if attempt or time.monotonic() >= deadline:
                raise
            print('Guest boot failed before APK installation; retrying once with wiped data.\n' + str(error), flush=True)
        except BaseException:
            # An unexpected startup failure must not leave a process behind or be retried.
            stop_failed_boot(adb, serial, process)
            raise
