#!/usr/bin/env bash
# =============================================================================
# yournote 构建辅助脚本 (云电脑受限内存版)
# 用法:
#   ./build.sh assembleDebug         # 调试版
#   ./build.sh assembleRelease       # 发布版 (需仓库根目录有 keystore.properties + keystore)
# 说明:
#   - 自动设置 JAVA_HOME / ANDROID_HOME / ANDROID_SDK_ROOT
#   - 用受限内存参数覆盖项目 gradle.properties (云电脑仅 ~3.9G 内存)
#   - 可附加任意 gradle 参数: ./build.sh assembleDebug --stacktrace
# =============================================================================
set -euo pipefail

BASE="$HOME/android-build"
PROJECT="$BASE/yournote"
export JAVA_HOME="$BASE/jdk-21.0.2"
export ANDROID_HOME="$BASE/android-sdk"
export ANDROID_SDK_ROOT="$BASE/android-sdk"
export PATH="$JAVA_HOME/bin:$PATH"

if [ ! -d "$PROJECT/.git" ]; then
  echo "!! 仓库不存在, 请先运行 setup-env.sh"
  exit 1
fi
if [ ! -x "$JAVA_HOME/bin/java" ]; then
  echo "!! JDK 不存在, 请先运行 setup-env.sh"
  exit 1
fi

cd "$PROJECT"
exec ./gradlew "$@" --no-daemon \
  -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=512m -XX:+UseParallelGC" \
  -Dkotlin.daemon.jvmargs="-Xmx1536m -XX:MaxMetaspaceSize=384m"
