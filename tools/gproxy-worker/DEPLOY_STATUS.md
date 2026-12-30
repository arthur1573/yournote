# gproxy worker 部署状态

- 时间（UTC）：2026-12-30 03:17:58
- 触发：push @ 7b33720
- 结果：成功
- workers.dev 子域：未知

## 部署后自检 /diag

```
（无输出）
```

## wrangler 输出（末尾 40 行）

```

 ⛅️ wrangler 4.177.0
────────────────────
Total Upload: 9.83 KiB / gzip: 3.30 KiB
Your Worker has access to the following bindings:
Binding                   Resource                  
env.PATH ("/gp")          Environment Variable      
env.SKEW_SEC ("300")      Environment Variable      

Uploaded gproxy (1.16 sec)
Deployed gproxy triggers (0.36 sec)
  https://gproxy.zhaoyatao.workers.dev
Current Version ID: a1bafc5c-970a-4114-b982-1d8cfc8b0c18

Cloudflare collects anonymous telemetry about your usage of Wrangler. Learn more at https://github.com/cloudflare/workers-sdk/tree/main/packages/wrangler/telemetry.md

 ⛅️ wrangler 4.177.0
────────────────────
🌀 Creating the secret for the Worker "gproxy"
✨ Success! Uploaded secret PASSWORD
```
