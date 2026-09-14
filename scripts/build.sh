#!/usr/bin/env bash
# =============================================================================
# yournote 构建脚本 (云电脑受限内存版)
#
# 用法:
#   bash scripts/build.sh assembleDebug          # 调试版 (默认)
#   bash scripts/build.sh assembleRelease        # 发布版 (需 keystore.properties)
#   bash scripts/build.sh assembleDebug --stacktrace   # 可附加任意 gradle 参数
#
# 说明 (云电脑踩坑固化):
#   - 脚本自动定位仓库根目录, 不依赖当前工作目录 (从 scripts/ 或 $HOME/android-build
#     的软链接调用均可)。
#   - 自动探测 JDK / Android SDK (优先 $HOME/android-build); 缺失时报错并提示先跑
#     scripts/setup-env.sh, 不会静默用系统旧版本。
#   - 云电脑内存约 3.9G, 用受限内存参数覆盖 gradle.properties 的大堆配置, 防止
#     Gradle/Kotlin daemon 因 OOM 被杀 (首次踩坑: 默认 3G 堆在编译中途被杀)。
#   - 依赖 ./gradlew (wrapper 走腾讯云镜像), 首次构建需下载依赖约 10-15 分钟。
# =============================================================================
set -euo pipefail

# 解析真实脚本路径 (兼容通过 $HOME/android-build/build.sh 软链接调用)
SCRIPT="$(readlink -f "${BASH_SOURCE[0]}")"
SCRIPT_DIR="$(cd "$(dirname "$SCRIPT")" && pwd)"
PROJECT="$(cd "$SCRIPT_DIR/.." && pwd)"

# ---------- 环境探测 ----------
BASE="$HOME/android-build"
JDK_DIR="$BASE/jdk-21.0.2"
SDK="$BASE/android-sdk"

if [ ! -x "$JDK_DIR/bin/java" ]; then
  echo "!! JDK 未安装 ($JDK_DIR)"
  echo "   请先运行: bash $PROJECT/scripts/setup-env.sh"
  exit 1
fi
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "!! Android SDK 未安装 ($SDK)"
  echo "   请先运行: bash $PROJECT/scripts/setup-env.sh"
  exit 1
fi

export JAVA_HOME="$JDK_DIR"
export ANDROID_HOME="$SDK"
export ANDROID_SDK_ROOT="$SDK"
export PATH="$JAVA_HOME/bin:$PATH"

if [ ! -f "$PROJECT/gradlew" ]; then
  echo "!! 缺少 gradlew wrapper, 仓库不完整: $PROJECT"
  exit 1
fi

cd "$PROJECT"

echo "==> 项目: $PROJECT"
echo "==> JDK : $("$JAVA_HOME/bin/java" -version 2>&1 | head -1)"
echo "==> SDK : $SDK"
echo "==> 分支: $(git branch --show-current)  HEAD: $(git log --oneline -1)"
echo "==> Gradle 参数: $*"
echo ""

exec ./gradlew "$@" --no-daemon \
  -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=512m -XX:+UseParallelGC" \
  -Dkotlin.daemon.jvmargs="-Xmx1536m -XX:MaxMetaspaceSize=384m"
