#!/usr/bin/env bash
# =============================================================================
# yournote 云电脑构建环境一键恢复脚本 (Linux, 无 sudo)
#
# 用途: 在新云电脑上重建 JDK 21 + Android SDK (platform 37 / build-tools 37.0.0)
#       + git 凭证 + 仓库 clone + 构建验证。
#
# 用法:
#   GITHUB_TOKEN=你的PAT ./setup-env.sh      # 首次 (无 ~/.git-credentials 时)
#   ./setup-env.sh                            # 已配置过凭证, 重跑 (幂等, 已装组件跳过)
#   SKIP_BUILD=1 ./setup-env.sh              # 只装环境不构建
#
# 前置要求:
#   - Token: GitHub -> Settings -> Developer settings -> Personal access tokens
#     (fine-grained token 必须勾选授权 yournote 仓库, 权限 Contents: Read;
#      token 只写入 ~/.git-credentials, 不写入仓库 remote URL)
#   - 磁盘 >= 2G, 内存 >= 3G (构建按受限内存参数跑)
#   - 无需 sudo; 所有文件装在 $HOME/android-build
#
# 云电脑踩坑固化 (本脚本已处理的问题):
#   1) JDK: 华为云镜像 URL 必须与版本目录完全一致 (21.0.2); 旧脚本写 17.0.2 目录
#      却取 21 的包, 返回 404 HTML, tar 报 "not in gzip format"。
#   2) 所有下载用 curl -fL + 解压前 file 校验, 404 页面/坏包立即报错, 不会伪装成功。
#   3) build-tools;37.0.0 经 sdkmanager 首次安装偶发失败, 回退 zip 链接也坏;
#      现在 sdkmanager 重试 3 次, zip 兜底仅作最后手段且先校验 zip 完整性。
#   4) platform 37 的 zip 内嵌套 android-37.0/ 目录, 已自动平铺。
#   5) $HOME/android-build/build.sh 软链接 -> yournote/scripts/build.sh,
#      之后直接用 ~/android-build/build.sh assembleDebug 即可。
# =============================================================================
set -euo pipefail

BASE="$HOME/android-build"
SDK="$BASE/android-sdk"
JDK_DIR="$BASE/jdk-21.0.2"
# 以下三项由环境变量覆盖；未设置时使用占位符，公开仓库不写死个人账号。
REPO_URL="${REPO_URL:-https://github.com/<your-owner>/yournote2.git}"
GIT_NAME="${GIT_NAME:-<your-github-username>}"
GIT_EMAIL="${GIT_EMAIL:-<your-github-email-or-noreply>}"
DL_OPTS=( -fL --noproxy "*" --retry 3 --retry-all-errors --connect-timeout 30 )

step() { echo ""; echo "==> [$1/7] $2"; }

# ---------- 通用下载校验 ----------
# 下载到 $1 (URL $2), 并用 $3(file 期望类型) 校验; 失败即退出。
download_and_check() {
  local out="$1" url="$2" expect="$3"
  echo "   下载 $(basename "$out") ($url)"
  curl "${DL_OPTS[@]}" --max-time 900 -o "$out" "$url"
  local kind
  kind="$(file -b "$out")"
  case "$expect" in
    gzip) echo "$kind" | grep -q "gzip" || { echo "!! 下载内容不是 gzip (可能 404 页面): $kind"; rm -f "$out"; exit 1; } ;;
    zip)  echo "$kind" | grep -qi "Zip archive" || { echo "!! 下载内容不是 zip (可能 404 页面): $kind"; rm -f "$out"; exit 1; } ;;
  esac
}

# ---------- [1/7] 目录准备 ----------
step 1 "目录准备"
mkdir -p "$BASE" "$SDK/cmdline-tools" "$SDK/platforms" "$SDK/build-tools" "$SDK/licenses"

# ---------- [2/7] JDK 21 (华为云镜像, 直连国内快) ----------
step 2 "JDK 21"
if [ ! -x "$JDK_DIR/bin/java" ]; then
  echo "   下载 jdk-21.0.2 (约 190MB)..."
  # 坑1修复: URL 目录与版本完全一致 (21.0.2), 旧脚本写成 17.0.2 会 404
  download_and_check "$BASE/jdk21.tar.gz" \
    "https://mirrors.huaweicloud.com/openjdk/21.0.2/openjdk-21.0.2_linux-x64_bin.tar.gz" gzip
  tar -xzf "$BASE/jdk21.tar.gz" -C "$BASE"
  rm -f "$BASE/jdk21.tar.gz"
  test -x "$JDK_DIR/bin/java" || { echo "!! JDK 解压后 bin/java 不存在"; exit 1; }
fi
"$JDK_DIR/bin/java" -version 2>&1 | head -1

# ---------- [3/7] Android SDK ----------
step 3 "Android SDK (platform 37 / build-tools 37.0.0)"

# cmdline-tools (官方 zip)
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "   下载 cmdline-tools (约 153MB)..."
  download_and_check "$BASE/cmdline-tools.zip" \
    "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip" zip
  rm -rf "$BASE/tmp-ct"
  unzip -q -o "$BASE/cmdline-tools.zip" -d "$BASE/tmp-ct"
  rm -rf "$SDK/cmdline-tools/latest"
  mv "$BASE/tmp-ct/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -rf "$BASE/tmp-ct" "$BASE/cmdline-tools.zip"
fi
test -x "$SDK/cmdline-tools/latest/bin/sdkmanager" || { echo "!! sdkmanager 缺失"; exit 1; }

# platform-tools (手动 zip, 比 sdkmanager 稳)
if [ ! -x "$SDK/platform-tools/adb" ]; then
  echo "   下载 platform-tools..."
  download_and_check "$BASE/platform-tools.zip" \
    "https://dl.google.com/android/repository/platform-tools_r37.0.1-linux.zip" zip
  unzip -q -o "$BASE/platform-tools.zip" -d "$SDK"
  rm -f "$BASE/platform-tools.zip"
fi

# platforms;android-37 (sdkmanager 元数据拉取易中断, 直接手动 zip)
if [ ! -f "$SDK/platforms/android-37/android.jar" ]; then
  echo "   下载 platform 37 (约 67MB)..."
  download_and_check "$BASE/platform37.zip" \
    "https://dl.google.com/android/repository/platform-37.0_r02.zip" zip
  mkdir -p "$SDK/platforms/android-37"
  unzip -q -o "$BASE/platform37.zip" -d "$SDK/platforms/android-37"
  # 坑4: zip 内嵌套 android-37.0/ 目录, 平铺到正确位置
  if [ -d "$SDK/platforms/android-37/android-37.0" ]; then
    mv "$SDK/platforms/android-37/android-37.0/"* "$SDK/platforms/android-37/"
    rmdir "$SDK/platforms/android-37/android-37.0"
  fi
  rm -f "$BASE/platform37.zip"
fi
test -f "$SDK/platforms/android-37/android.jar" || { echo "!! android.jar 缺失"; exit 1; }

# build-tools;37.0.0 (坑3修复: sdkmanager 重试 3 次, zip 兜底最后用且校验)
if [ ! -x "$SDK/build-tools/37.0.0/aapt" ]; then
  export JAVA_HOME="$JDK_DIR"
  export PATH="$JAVA_HOME/bin:$PATH"
  echo "   安装 build-tools 37.0.0 (sdkmanager, 失败自动重试)..."
  installed=0
  for attempt in 1 2 3; do
    echo "   尝试 $attempt/3 ..."
    if yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" \
        --sdk_root="$SDK" --install "build-tools;37.0.0" > /dev/null 2>&1 \
        && [ -x "$SDK/build-tools/37.0.0/aapt" ]; then
      installed=1
      break
    fi
    echo "   第 $attempt 次失败, 5 秒后重试..."
    sleep 5
  done
  if [ "$installed" != "1" ]; then
    echo "   sdkmanager 3 次均失败, 尝试手动 zip 兜底..."
    # 注意: build-tools_r37-linux.zip 曾验证为坏包 (坑3); 兜底下载后先校验 zip 再解压
    download_and_check "$BASE/build-tools.zip" \
      "https://dl.google.com/android/repository/build-tools_r37-linux.zip" zip
    rm -rf "$SDK/build-tools/37.0.0"
    mkdir -p "$SDK/build-tools/37.0.0"
    unzip -q -o "$BASE/build-tools.zip" -d "$SDK/build-tools/37.0.0"
    rm -f "$BASE/build-tools.zip"
  fi
fi
test -x "$SDK/build-tools/37.0.0/aapt" || { echo "!! build-tools 37.0.0 安装失败, 请重跑本脚本"; exit 1; }

# licenses (AGP 构建检查)
printf "24333f8a63b6825ea9c5514f83c2829b004d1fee\n" > "$SDK/licenses/android-sdk-license"
printf "84831b9409646a918e30573bab4c9c91346d8abd\n" > "$SDK/licenses/android-sdk-preview-license"
printf "d56f5187479451eabf01fb78af6dfcb131a6481e\n" > "$SDK/licenses/android-googletv-license"
printf "601085b94cd77f0b54ff86406957099ebe79c4d\n" > "$SDK/licenses/android-sdk-arm-dbt-license"
printf "33b6a2b64607f11b759f320ef9dff4ae5c47d97\n" > "$SDK/licenses/google-gdk-license"
printf "e9acab5b5fbb560a72cfaecce8946896ff6aab9\n" > "$SDK/licenses/mips-android-sysimage-license"

# ---------- [4/7] git 凭证与身份 ----------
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

# ---------- [5/7] clone 仓库 ----------
step 5 "clone 仓库"
if [ ! -d "$BASE/yournote/.git" ]; then
  git clone "$REPO_URL" "$BASE/yournote"
fi
cd "$BASE/yournote"
git config user.name "$GIT_NAME" 2>/dev/null || true
git config user.email "$GIT_EMAIL" 2>/dev/null || true
git pull --ff-only 2>/dev/null || true
echo "   当前分支: $(git branch --show-current)  最新提交: $(git log --oneline -1)"

# ---------- [6/7] 便捷入口软链接 ----------
step 6 "便捷入口"
# 坑5: 让 ~/android-build/build.sh 直接可用 (build.sh 会 readlink 解析自身位置)
ln -sf "$BASE/yournote/scripts/build.sh" "$BASE/build.sh"
echo "   $BASE/build.sh -> yournote/scripts/build.sh"

# ---------- [7/7] 构建验证 ----------
if [ -z "${SKIP_BUILD:-}" ]; then
  step 7 "构建验证 (assembleDebug, 首次约 10-15 分钟含依赖下载)"
  bash "$BASE/build.sh" assembleDebug
fi

echo ""
echo "=============================================================================="
echo "✅ 环境恢复完成"
echo "   APK: $BASE/yournote/build/outputs/apk/debug/yournote-debug.apk"
echo "   以后构建: $BASE/build.sh assembleDebug   (或 bash $BASE/yournote/scripts/build.sh)"
echo "   重跑本脚本可跳过已装组件 (幂等)"
echo "=============================================================================="
