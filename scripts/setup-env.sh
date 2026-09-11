#!/usr/bin/env bash
# =============================================================================
# yournote 云电脑构建环境一键恢复脚本 (Linux)
# 用途: 在新云电脑上重建 JDK17 + Android SDK(platform37) + git 凭证 + 仓库 clone + 构建验证
# 用法:
#   GITHUB_TOKEN=你的PAT ./setup-env.sh      # 首次(无 ~/.git-credentials 时)
#   ./setup-env.sh                            # 已配置过凭证, 重跑(幂等, 组件已存在会跳过)
#
# 前置要求:
#   - Token: GitHub -> Settings -> Developer settings -> Personal access tokens
#     (fine-grained token 必须勾选授权 yournote 仓库, 权限 Contents: Read)
#   - 磁盘 >= 2G, 内存 >= 3G (构建时按受限内存参数跑)
#   - 无需 sudo; 所有文件装在 $HOME/android-build
# =============================================================================
set -euo pipefail

BASE="$HOME/android-build"
SDK="$BASE/android-sdk"
JDK_DIR="$BASE/jdk-17.0.2"
REPO_URL="https://github.com/arthur1573/yournote.git"
GIT_NAME="arthur1573"
GIT_EMAIL="dev@yournote.local"

step() { echo ""; echo "==> [$1/6] $2"; }

# ---------- [1/6] 目录准备 ----------
step 1 "目录准备"
mkdir -p "$BASE" "$SDK/cmdline-tools" "$SDK/platforms" "$SDK/build-tools" "$SDK/licenses"

# ---------- [2/6] JDK 17 (华为云镜像, 直连国内快) ----------
step 2 "JDK 17"
if [ ! -x "$JDK_DIR/bin/java" ]; then
  echo "   下载 jdk-17.0.2 (约 187MB)..."
  curl -s --noproxy "*" -L --retry 3 --max-time 600 -o "$BASE/jdk17.tar.gz" \
    "https://mirrors.huaweicloud.com/openjdk/17.0.2/openjdk-17.0.2_linux-x64_bin.tar.gz"
  tar -xzf "$BASE/jdk17.tar.gz" -C "$BASE"
  rm -f "$BASE/jdk17.tar.gz"
fi
"$JDK_DIR/bin/java" -version 2>&1 | head -1

# ---------- [3/6] Android SDK ----------
step 3 "Android SDK (platform 37)"
# cmdline-tools
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "   下载 cmdline-tools (约 153MB)..."
  curl -s --noproxy "*" -L --retry 3 --max-time 600 -o "$BASE/cmdline-tools.zip" \
    "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
  unzip -q -o "$BASE/cmdline-tools.zip" -d "$BASE/tmp-ct"
  mv "$BASE/tmp-ct/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -rf "$BASE/tmp-ct" "$BASE/cmdline-tools.zip"
fi

# platform-tools (手动 zip, 比 sdkmanager 稳)
if [ ! -x "$SDK/platform-tools/adb" ]; then
  echo "   下载 platform-tools..."
  curl -s --noproxy "*" -L --retry 3 --max-time 300 -o "$BASE/platform-tools.zip" \
    "https://dl.google.com/android/repository/platform-tools_r37.0.1-linux.zip"
  unzip -q -o "$BASE/platform-tools.zip" -d "$SDK"
  rm -f "$BASE/platform-tools.zip"
fi

# platforms;android-37 (sdkmanager 元数据拉取易中断, 直接手动 zip)
if [ ! -f "$SDK/platforms/android-37/android.jar" ]; then
  echo "   下载 platform 37 (约 67MB)..."
  curl -s --noproxy "*" -L --retry 3 --max-time 600 -o "$BASE/platform37.zip" \
    "https://dl.google.com/android/repository/platform-37.0_r02.zip"
  mkdir -p "$SDK/platforms/android-37"
  unzip -q -o "$BASE/platform37.zip" -d "$SDK/platforms/android-37"
  # zip 内嵌套 android-37.0/ 目录, 移到正确位置
  if [ -d "$SDK/platforms/android-37/android-37.0" ]; then
    mv "$SDK/platforms/android-37/android-37.0/"* "$SDK/platforms/android-37/"
    rmdir "$SDK/platforms/android-37/android-37.0"
  fi
  rm -f "$BASE/platform37.zip"
fi

# build-tools;37.0.0 (sdkmanager 安装, 已验证可行)
if [ ! -x "$SDK/build-tools/37.0.0/aapt" ]; then
  echo "   安装 build-tools 37.0.0..."
  export JAVA_HOME="$JDK_DIR"
  export PATH="$JAVA_HOME/bin:$PATH"
  yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --install "build-tools;37.0.0" > /dev/null 2>&1 || {
    echo "   sdkmanager 失败, 手动下载 build-tools..."
    curl -s --noproxy "*" -L --retry 3 --max-time 300 -o "$BASE/build-tools.zip" \
      "https://dl.google.com/android/repository/build-tools_r37-linux.zip"
    mkdir -p "$SDK/build-tools/37.0.0"
    unzip -q -o "$BASE/build-tools.zip" -d "$SDK/build-tools/37.0.0"
    rm -f "$BASE/build-tools.zip"
  }
fi

# licenses (AGP 构建检查)
printf "24333f8a63b6825ea9c5514f83c2829b004d1fee\n" > "$SDK/licenses/android-sdk-license"
printf "84831b9409646a918e30573bab4c9c91346d8abd\n" > "$SDK/licenses/android-sdk-preview-license"
printf "d56f5187479451eabf01fb78af6dfcb131a6481e\n" > "$SDK/licenses/android-googletv-license"
printf "601085b94cd77f0b54ff86406957099ebe79c4d\n" > "$SDK/licenses/android-sdk-arm-dbt-license"
printf "33b6a2b64607f11b759f320ef9dff4ae5c47d97\n" > "$SDK/licenses/google-gdk-license"
printf "e9acab5b5fbb560a72cfaecce8946896ff6aab9\n" > "$SDK/licenses/mips-android-sysimage-license"

# ---------- [4/6] git 凭证与身份 ----------
step 4 "git 凭证与身份"
if [ ! -f "$HOME/.git-credentials" ]; then
  if [ -z "${GITHUB_TOKEN:-}" ]; then
    echo "!! 缺少 GITHUB_TOKEN"
    echo "   生成方式: GitHub -> Settings -> Developer settings -> Personal access tokens"
    echo "   fine-grained token 需勾选授权 yournote 仓库 (Contents: Read)"
    echo "   然后重跑: GITHUB_TOKEN=你的PAT ./setup-env.sh"
    exit 1
  fi
  umask 077
  printf 'https://x-access-token:%s@github.com\n' "$GITHUB_TOKEN" > "$HOME/.git-credentials"
  chmod 600 "$HOME/.git-credentials"
  git config --global credential.helper store
  echo "   git 凭证已写入 ~/.git-credentials (权限 600)"
else
  echo "   已存在 ~/.git-credentials, 跳过"
fi

# ---------- [5/6] clone 仓库 ----------
step 5 "clone 仓库"
if [ ! -d "$BASE/yournote/.git" ]; then
  git clone "$REPO_URL" "$BASE/yournote"
fi
cd "$BASE/yournote"
git config user.name "$GIT_NAME" 2>/dev/null || true
git config user.email "$GIT_EMAIL" 2>/dev/null || true
git pull --ff-only 2>/dev/null || true
echo "   当前分支: $(git branch --show-current)  最新提交: $(git log --oneline -1)"

# ---------- [6/6] 构建验证 ----------
if [ -z "${SKIP_BUILD:-}" ]; then
  step 6 "构建验证 (assembleDebug, 首次约 10-15 分钟含依赖下载)"
  export JAVA_HOME="$JDK_DIR"
  export PATH="$JAVA_HOME/bin:$PATH"
  export ANDROID_HOME="$SDK"
  export ANDROID_SDK_ROOT="$SDK"
  cd "$BASE/yournote"
  ./gradlew assembleDebug --no-daemon \
    -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=512m -XX:+UseParallelGC" \
    -Dkotlin.daemon.jvmargs="-Xmx1536m -XX:MaxMetaspaceSize=384m"
fi

echo ""
echo "=============================================================================="
echo "✅ 环境恢复完成"
echo "   APK: $BASE/yournote/build/outputs/apk/debug/yournote-debug.apk"
echo "   以后构建: $BASE/build.sh assembleDebug"
echo "   重跑本脚本可跳过已装组件 (幂等)"
echo "=============================================================================="
