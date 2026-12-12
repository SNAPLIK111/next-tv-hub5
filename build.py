"""Build a signed APK with JDK 17, Android SDK 35 and Python 3 (no Gradle dependencies)."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
import zipfile


def build():
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("jdk", "build-tools", "android-jar", "keystore", "output"):
        parser.add_argument("--" + arg, type=Path, required=True)
    parser.add_argument("--alias", default="grafit")
    args = parser.parse_args()
    if "GRAFIT_KEY_PASSWORD" not in os.environ:
        parser.error("Set GRAFIT_KEY_PASSWORD to the keystore and key password.")
    root = Path(__file__).resolve().parent
    jdk = args.jdk.resolve() / "bin"
    tools = args.build_tools.resolve()
    platform = args.android_jar.resolve()
    output = args.output.resolve()
    output.parent.mkdir(exist_ok=True, parents=True)
    suffix = ".exe" if os.name == "nt" else ""

    def run(*cmd):
        subprocess.run([str(x) for x in cmd], check=True)

    with tempfile.TemporaryDirectory() as work:
        tmp = Path(work)
        classes = tmp / "classes"
        classes.mkdir()
        gen = tmp / "gen"
        gen.mkdir()
        aapt = tools / ("aapt2" + suffix)
        res = tmp / "res.zip"
        apk = tmp / "base.apk"
        run(aapt, "compile", "--dir", root / "res", "-o", res)
        run(aapt, "link", "-I", platform, "--manifest", root / "AndroidManifest.xml",
            "--java", gen, "-o", apk, res)
        sources = list((root / "src").rglob("*.java")) + list(gen.rglob("*.java"))
        run(jdk / ("javac" + suffix), "-source", "8", "-target", "8", "-encoding", "UTF-8",
            "-bootclasspath", os.pathsep.join(map(str, (tools / "core-lambda-stubs.jar", platform))),
            "-d", classes, *sources)
        classjar = tmp / "classes.jar"
        with zipfile.ZipFile(classjar, "w") as archive:
            for f in classes.rglob("*.class"):
                archive.write(f, f.relative_to(classes))
        java = jdk / ("java" + suffix)
        run(java, "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8",
            "--release", "--min-api", "21", "--lib", platform, "--output", tmp, classjar)
        with zipfile.ZipFile(apk, "a") as archive:
            archive.write(tmp / "classes.dex", "classes.dex", compress_type=zipfile.ZIP_DEFLATED)
        aligned = tmp / "aligned.apk"
        run(tools / ("zipalign" + suffix), "-f", "4", apk, aligned)
        signer = tools / "lib/apksigner.jar"
        run(java, "-jar", signer, "sign", "--ks", args.keystore, "--ks-key-alias", args.alias,
            "--ks-pass", "env:GRAFIT_KEY_PASSWORD", "--key-pass", "env:GRAFIT_KEY_PASSWORD",
            "--v4-signing-enabled", "false", "--out", output, aligned)
        run(java, "-jar", signer, "verify", "--verbose", output)


if __name__ == "__main__":
    build()
