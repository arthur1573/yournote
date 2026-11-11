# yournote CI 构建环境容器

把 Android 构建环境（JDK 21 + Android SDK 37 + Gradle 全量依赖缓存 + 部署工具）打包成 Docker 镜像，
GitHub Actions 主 CI 直接以容器方式运行，冷启动即可构建，无需再装环境、下载依赖。

## 镜像

- GHCR（主分发，私有仓库下默认私有）：`ghcr.io/arthur1573/yournote2/build-env`
- Docker Hub（开源分发）：`docker.io/arthur1573/yournote-build-env`
- Tag：`:0.2`（当前分支）/ `:latest`
- 内容：
  - JDK 21（openjdk-21-headless）
  - Android SDK：cmdline-tools + platform-tools + platforms;android-37.0 + build-tools 36/37
  - Gradle 9.7.1 wrapper 发行版 + **项目全量依赖缓存**（构建时真实编译一次预填）
  - Node.js 22 LTS（wrangler 4.131.1 要求 ≥22）
  - 全局 wrangler 4.131.1（Pages/R2 部署）
  - GitHub CLI 2.63.2（release 上传）

## GitHub Actions 自动流程（生产）

- 主 CI（`.github/workflows/android-build.yml`）以 `container: ghcr.io/…/build-env:0.2` 运行。
- 镜像由 `.github/workflows/build-env.yml` 构建推送：
  - 手动触发（workflow_dispatch）
  - 或 push 命中 `docker/Dockerfile` 时自动重建（`docker/README.md`、`docker-compose.yml` 等文档改动不会触发）
  - 同时推送 GHCR 与 Docker Hub 双仓库
  - Docker Hub 需要仓库 Secret `DOCKERHUB`（支持两种格式：`用户名:访问令牌`，或只填 `访问令牌` 时用户名固定为 arthur1573；令牌在 hub.docker.com → Account Settings → Security 生成）；未配置时登录步骤跳过、docker.io 推送会失败

## 本地使用（需要本机装有 Docker）

私有仓库的 GHCR 包需先登录：

```bash
docker login ghcr.io -u arthur1573   # 密码用有 packages:read 权限的 PAT
```

### 方式一：docker compose 构建（推荐）

```bash
docker compose -f docker-compose.yml up --build
# 产物：build/outputs/apk/debug/yournote-debug.apk
```

### 方式二：直接 docker run

```bash
# debug（无需签名）
docker run --rm -v "$PWD":/src ghcr.io/arthur1573/yournote2/build-env:0.2 \
  bash -c "cd /src && ./gradlew assembleDebug"

# release（需在项目根提供 keystore.properties 与签名文件）
docker run --rm -v "$PWD":/src ghcr.io/arthur1573/yournote2/build-env:0.2 \
  bash -c "cd /src && ./gradlew assembleRelease"
```

> 首次运行容器内会生成独立 Gradle 缓存（镜像自带的是只读缓存），构建后产物在本地 `build/` 目录。

## 开源 / 自建（fork 后如何构建自己的镜像）

任何人拿到本仓库都能构建自己的构建环境镜像，不依赖本项目的 GHCR/Docker Hub：

### 方式一：fork 后自动（零配置）

主 CI 的镜像地址写的是 `ghcr.io/${{ github.repository }}/build-env:0.2`，
fork 后 `github.repository` 自动变成你的名字（如 `you/yournote`）。第一次 push 命中 `docker/Dockerfile`
时，`build-env.yml` 会自动在**你自己的 GHCR 命名空间**下构建并推送镜像，主 CI 随即使用。

### 方式二：本地 docker build（不依赖 GitHub Actions）

```bash
docker build -f docker/Dockerfile -t yournote-build-env:0.2 .
# 然后推送到你自己的任意 registry
docker tag yournote-build-env:0.2 registry.example.com/you/yournote-build-env:0.2
docker push registry.example.com/you/yournote-build-env:0.2
```

构建耗时约 8-10 分钟（含 JDK/SDK/依赖预热），之后本地或 CI 都直接复用。

### 分发位置建议

| 场景 | 用什么 |
|---|---|
| 开源给社区直接用 | Docker Hub（`docker pull` 免登录、无平台限制） |
| fork 后自己 CI 用 | 自己的 GHCR（workflow 自动跟随） |
| 私有仓库内协作 | 私有 GHCR（当前默认） |

## 为什么用容器

| 步骤 | 旧流程（runner 现装） | 容器流程 |
|---|---|---|
| JDK 21 + Android SDK 37 | 每次 ~1 分钟 | 镜像内置，0 |
| Gradle 依赖下载 | 每次 1-2 分钟 | 镜像预热，0 |
| wrangler / gh CLI | npx 解析或另装 | 镜像内置，0 |
