"""Records the code the app runs at launch and on its main screens, and writes app/src/main/baseline-prof.txt.

Run it from the repo root with the API_26 emulator started: python tools/startup-profile/record.py emulator-5554
It uninstalls the app there, which deletes its data, so it refuses every other device.
"""
import collections, glob, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

SDK = os.path.join(os.environ["LOCALAPPDATA"], "Android", "Sdk")
ADB = os.path.join(SDK, "platform-tools", "adb.exe")
APP = "app.maritime.worldtime"
PROFILE = f"/data/misc/profiles/cur/0/{APP}/primary.prof"
OUT = "app/src/main/baseline-prof.txt"


def run(*command):
    return subprocess.run(command, check=True, capture_output=True, text=True, encoding="utf-8").stdout


def adb(*command):
    return run(ADB, "-s", sys.argv[1], *command)


def launch():
    adb("shell", "am", "force-stop", APP)
    adb("shell", "am", "start", "-W", "-n", f"{APP}/com.maritime.app.MainActivity")
    time.sleep(6)


def tap(label):
    adb("shell", "uiautomator", "dump", "/data/local/tmp/ui.xml")
    nodes = ET.fromstring(adb("shell", "cat", "/data/local/tmp/ui.xml")).iter("node")
    found = [n for n in nodes if label in (n.get("text"), n.get("content-desc"))]
    if not found:
        sys.exit(f"not on screen: {label}")
    left, top, right, bottom = map(int, re.findall(r"\d+", found[-1].get("bounds")))
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
    time.sleep(3)


def save():
    """Android writes its recording to disk on this signal."""
    adb("shell", "kill", "-s", "SIGUSR1", adb("shell", "pidof", APP).strip())
    time.sleep(3)


def record():
    """Full names only: R8 would shorten them, and the build renames the rules itself."""
    run(os.path.abspath("gradlew.bat"), "assembleRelease", "-Punshrunk")
    tools = max(glob.glob(os.path.join(SDK, "build-tools", "*")), key=lambda p: [int(n) for n in re.findall(r"\d+", os.path.basename(p))])
    apk = "app/build/outputs/apk/release/unshrunk.apk"
    run(os.path.join(tools, "apksigner.bat"), "sign", "--ks", os.path.expanduser("~/.android/debug.keystore"),
        "--ks-pass", "pass:android", "--out", apk, "app/build/outputs/apk/release/app-release-unsigned.apk")
    adb("root")
    adb("wait-for-device")
    subprocess.run([ADB, "-s", sys.argv[1], "uninstall", APP], capture_output=True)
    adb("install", apk)
    launch()
    tap("Start")
    for _ in range(3):
        launch()
        save()
    adb("shell", "input", "swipe", "800", "500", "300", "450", "700")
    save()
    tap("Search places")
    adb("shell", "input", "text", "manila")
    time.sleep(3)
    tap("Manila")
    save()
    tap("Places")
    save()
    tap("Position")
    save()
    installed = adb("shell", "pm", "path", APP).strip().removeprefix("package:")
    dump = adb("shell", "profman", "--dump-classes-and-methods", f"--profile-file={PROFILE}", f"--apk={installed}", f"--dex-location={installed}")
    return set(re.findall(r"^[HSP]*(L\S+)", dump, re.M))


def library_rules():
    run(os.path.abspath("gradlew.bat"), ":app:mergeReleaseArtProfile")
    exact, patterns = set(), collections.defaultdict(list)
    with open("app/build/intermediates/merged_art_profile/release/mergeReleaseArtProfile/baseline-prof.txt", encoding="utf-8") as merged:
        for flags, rule in re.findall(r"^([HSP]*)(L\S+)", merged.read(), re.M):
            if "->" in rule and "H" not in flags:
                continue
            if "*" in rule:
                assert len(rule.split("*")[0]) >= 12, f"too short for the lookup below: {rule}"
                pattern = re.escape(rule).replace(r"\*\*", ".*").replace(r"\*", "[^/;]*")
                patterns[rule.split("*")[0][:12]].append(re.compile(pattern + "$"))
            else:
                exact.add(rule)
    return lambda rule: rule in exact or any(p.match(rule) for p in patterns[rule[:12]])


def main():
    if adb("emu", "avd", "name").split()[0] != "API_26":
        sys.exit("not the API_26 emulator")
    # The app installs its own profile at launch, so an old list would end up in the new recording.
    if os.path.exists(OUT):
        os.remove(OUT)
    recorded = record()
    covered = library_rules()
    rules = sorted(rule for rule in recorded if not covered(rule))
    if not any(rule.startswith("Lcom/maritime/app/MainActivity;") for rule in rules):
        sys.exit("the recording does not contain the app's own start-up code")
    with open(OUT, "w", encoding="utf-8", newline="\n") as out:
        out.writelines(("HSP" if "->" in rule else "") + rule + "\n" for rule in rules)
    print(f"{len(recorded)} recorded, {len(rules)} kept")


if __name__ == "__main__":
    main()
