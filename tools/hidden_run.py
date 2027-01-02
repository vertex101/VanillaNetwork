r"""Runs a command on a separate, invisible Windows desktop, so its windows never show up, take focus or grab the mouse.

Usage: python tools/hidden_run.py [--timeout SECONDS] [--watch] COMMAND [ARGUMENTS...]
Example: python tools/hidden_run.py .\gradlew.bat --no-daemon runVisualCheck

Use --no-daemon with Gradle: an already running daemon would open the game on the normal desktop.
--watch reports any window of the command that appears on the normal desktop, and whether one was open on the hidden one.
Everything the command started is stopped when it ends or takes too long.
"""
import argparse
import ctypes
import subprocess
import sys
import time
from ctypes import wintypes as w

k32 = ctypes.WinDLL("kernel32", use_last_error=True)
u32 = ctypes.WinDLL("user32", use_last_error=True)
NAME = "HiddenTests"


class StartupInfo(ctypes.Structure):
    _fields_ = [("cb", w.DWORD), ("lpReserved", w.LPWSTR), ("lpDesktop", w.LPWSTR), ("lpTitle", w.LPWSTR),
                ("dwX", w.DWORD), ("dwY", w.DWORD), ("dwXSize", w.DWORD), ("dwYSize", w.DWORD),
                ("dwXCountChars", w.DWORD), ("dwYCountChars", w.DWORD), ("dwFillAttribute", w.DWORD),
                ("dwFlags", w.DWORD), ("wShowWindow", w.WORD), ("cbReserved2", w.WORD), ("lpReserved2", ctypes.c_void_p),
                ("hStdInput", w.HANDLE), ("hStdOutput", w.HANDLE), ("hStdError", w.HANDLE)]


class ProcessInfo(ctypes.Structure):
    _fields_ = [("hProcess", w.HANDLE), ("hThread", w.HANDLE), ("dwProcessId", w.DWORD), ("dwThreadId", w.DWORD)]


class JobLimits(ctypes.Structure):
    _fields_ = [("times", ctypes.c_int64 * 2), ("LimitFlags", w.DWORD), ("sizes", ctypes.c_size_t * 2),
                ("ActiveProcessLimit", w.DWORD), ("Affinity", ctypes.c_size_t), ("classes", w.DWORD * 2),
                ("io", ctypes.c_uint64 * 6), ("memory", ctypes.c_size_t * 4)]


class JobPids(ctypes.Structure):
    _fields_ = [("assigned", w.DWORD), ("count", w.DWORD), ("pids", ctypes.c_size_t * 256)]


ENUM = ctypes.WINFUNCTYPE(w.BOOL, w.HWND, w.LPARAM)
u32.CreateDesktopW.restype = w.HANDLE
u32.CreateDesktopW.argtypes = [w.LPCWSTR, ctypes.c_void_p, ctypes.c_void_p, w.DWORD, w.DWORD, ctypes.c_void_p]
u32.EnumDesktopWindows.argtypes = [w.HANDLE, ENUM, w.LPARAM]
k32.CreateJobObjectW.restype = w.HANDLE
k32.GetStdHandle.restype = w.HANDLE
for function in (k32.AssignProcessToJobObject, k32.TerminateJobObject, k32.SetInformationJobObject, k32.QueryInformationJobObject,
                 k32.ResumeThread, k32.WaitForSingleObject, k32.GetExitCodeProcess, k32.SetHandleInformation, k32.CloseHandle):
    function.argtypes = None


def check(result):
    if not result:
        raise ctypes.WinError(ctypes.get_last_error())
    return result


def windows(desktop, pids):
    """Titles of the visible windows these processes have on a desktop; None means the normal one."""
    found = []

    @ENUM
    def visit(window, _):
        pid = w.DWORD()
        u32.GetWindowThreadProcessId(window, ctypes.byref(pid))
        if pid.value in pids and u32.IsWindowVisible(window):
            title = ctypes.create_unicode_buffer(200)
            u32.GetWindowTextW(window, title, 200)
            found.append(title.value or "(no title)")
        return True

    u32.EnumDesktopWindows(desktop, visit, 0)
    return found


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--timeout", type=float, default=150)
    parser.add_argument("--watch", action="store_true")
    parser.add_argument("command", nargs=argparse.REMAINDER)
    options = parser.parse_args()

    desktop = check(u32.CreateDesktopW(NAME, None, None, 0, 0x10000000, None))
    job = w.HANDLE(check(k32.CreateJobObjectW(None, None)))
    limits = JobLimits(LimitFlags=0x2000)  # stop everything when this script ends
    check(k32.SetInformationJobObject(job, 9, ctypes.byref(limits), ctypes.sizeof(limits)))

    startup = StartupInfo(lpDesktop="WinSta0\\" + NAME, dwFlags=0x100)
    startup.cb = ctypes.sizeof(startup)
    for field, number in (("hStdInput", -10), ("hStdOutput", -11), ("hStdError", -12)):
        handle = k32.GetStdHandle(number)
        if handle:
            k32.SetHandleInformation(w.HANDLE(handle), 1, 1)
        setattr(startup, field, handle)
    line = ctypes.create_unicode_buffer(subprocess.list2cmdline(["cmd.exe", "/d", "/c", *options.command]))
    process = ProcessInfo()
    # Suspended until it is in the job; without a console window.
    check(k32.CreateProcessW(None, line, None, None, True, 0x4 | 0x08000000, None, None, ctypes.byref(startup), ctypes.byref(process)))
    check(k32.AssignProcessToJobObject(job, w.HANDLE(process.hProcess)))
    k32.ResumeThread(w.HANDLE(process.hThread))

    shown, hidden, end = set(), set(), time.time() + options.timeout
    while (running := k32.WaitForSingleObject(w.HANDLE(process.hProcess), 250) != 0) and time.time() < end:
        if options.watch:
            members = JobPids()
            k32.QueryInformationJobObject(job, 3, ctypes.byref(members), ctypes.sizeof(members), None)
            pids = set(members.pids[:members.count])
            shown.update(windows(None, pids))
            hidden.update(windows(desktop, pids))
    code = w.DWORD(124)
    if not running:
        k32.GetExitCodeProcess(w.HANDLE(process.hProcess), ctypes.byref(code))
    k32.TerminateJobObject(job, 1)
    if options.watch:
        print("windows on the normal desktop:", sorted(shown) or "none", "| on the hidden one:", sorted(hidden) or "none", file=sys.stderr)
    return code.value


if __name__ == "__main__":
    sys.exit(main())
