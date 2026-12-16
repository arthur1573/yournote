# syntax=docker/dockerfile:1
# yournote Android CI 构建环境镜像
#
# 由 .github/workflows/build-env.yml 自动构建并推送到 GHCR：
#   ghcr.io/arthur1573/yournote2/build-env:0.3
#
# 镜像内容（对应项目的真实构建链）：
#   - JDK 21（Temurin/Ubuntu openjdk-21，与 CI 一致）
#   - Android SDK：cmdline-tools + platform-tools + platforms;android-37 + build-tools 36/37
#     + NDK 27.2.12479018 + CMake 3.22.1（项目 LLM 推理 native 库需要）
#     （compileSdk 37 / targetSdk 37 / minSdk 24）
#   - Gradle 9.7.1 wrapper 发行版（预下载到 /root/.gradle/wrapper/dists）
#   - 项目全量依赖缓存（镜像构建时真实跑一次 assembleDebug，保留 ~/.gradle/caches）
#   - 全局 wrangler@4.134.0（Pages/R2 部署直接用，省去 npx 解析）
#
# 主 CI（android-build.yml）直接以 container 方式跑在这个镜像里，
# 冷启动即可复用全部依赖缓存，无需再装 JDK/SDK/下载依赖。

FROM ubuntu:24.04

ENV DEBIAN_FRONTEND=noninteractive
ENV ANDROID_HOME=/opt/android-sdk
ENV JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
ENV PATH="${JAVA_HOME}/bin:${ANDROID_HOME}/cmdline-tools/latest/bin:${ANDROID_HOME}/platform-tools:${PATH}"

# 基础工具链：JDK 21 + git（versionCode/versionName 依赖 git 命令）+ curl/unzip（SDK 安装）
RUN apt-get update && apt-get install -y --no-install-recommends \
        openjdk-21-jdk-headless \
        git ca-certificates curl wget unzip zip \
        python3 \
    && rm -rf /var/lib/apt/lists/*

# Node.js 22 LTS（ubuntu:24.04 自带 node 18 太老，wrangler 4.134 要求 >=22；
# 官方二进制覆盖 apt 的 node/npm，同时供 actions/cache 运行时使用）
RUN wget -q https://nodejs.org/dist/v22.16.0/node-v22.16.0-linux-x64.tar.gz -O /tmp/node.tgz \
    && tar -xzf /tmp/node.tgz -C /usr/local --strip-components=1 \
    && rm /tmp/node.tgz \
    && node --version && npm --version

# Android SDK：cmdline-tools + 平台与构建工具（AGP 9.4 需要的组件）
RUN mkdir -p "${ANDROID_HOME}/cmdline-tools" \
    && wget -q https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O /tmp/clt.zip \
    && unzip -q /tmp/clt.zip -d "${ANDROID_HOME}/cmdline-tools" \
    && mv "${ANDROID_HOME}/cmdline-tools/cmdline-tools" "${ANDROID_HOME}/cmdline-tools/latest" \
    && rm /tmp/clt.zip \
    && yes | sdkmanager --licenses >/dev/null \
    && sdkmanager --install "platform-tools" "platforms;android-37.0" "build-tools;36.0.0" "build-tools;37.0.0" "ndk;27.2.12479018" "cmake;3.22.1"

# 全局 wrangler：Pages/R2 部署步骤直接调用
RUN npm install -g wrangler@4.134.0

# GitHub CLI：release 创建/上传用（apt 源不可靠时用官方二进制）
RUN wget -q https://github.com/cli/cli/releases/download/v2.63.2/gh_2.63.2_linux_amd64.tar.gz -O /tmp/gh.tgz \
    && tar -xzf /tmp/gh.tgz -C /opt \
    && mv /opt/gh_2.63.2_linux_amd64/bin/gh /usr/local/bin/ \
    && rm -rf /opt/gh_2.63.2_linux_amd64 /tmp/gh.tgz \
    && gh --version | head -1

# 预下载 Gradle wrapper 发行版 + 项目全量依赖并真实编译一次。
# 构建完成后只保留 ~/.gradle/caches 与 wrapper/dists，删除源码与构建产物。
# llama.cpp 是 native 推理库的外部源码（项目通过 env LLAMA_SRC 定位）：
# 固定 clone 与本地开发一致的 commit，供预热编译使用，构建后一并删除。
COPY . /src
WORKDIR /src
RUN mkdir -p /opt/llama.cpp \
    && curl -fsSL https://codeload.github.com/ggml-org/llama.cpp/tar.gz/0a8b29a607604625b4351760a849a96140464abe | tar -xz --strip-components=1 -C /opt/llama.cpp \
    && cd /src \
    && LLAMA_SRC=/opt/llama.cpp ./gradlew --no-daemon assembleDebug --console=plain \
    && rm -rf /src/build /src/.gradle /src/.kotlin /opt/llama.cpp /root/.gradle/daemon /root/.gradle/caches/*.lock

WORKDIR /
CMD ["bash"]
