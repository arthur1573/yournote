# gproxy worker 部署状态

- 时间（UTC）：2026-12-30 03:00:20
- 触发：push @ bf323cd
- 结果：成功
- workers.dev 子域：未知

## wrangler 输出（末尾 40 行）

```

 ⛅️ wrangler 4.177.0
────────────────────
Total Upload: 9.65 KiB / gzip: 3.24 KiB
Worker Startup Time: 1 ms
Your Worker has access to the following bindings:
Binding                   Resource                  
env.PATH ("/gp")          Environment Variable      
env.SKEW_SEC ("300")      Environment Variable      

Uploaded gproxy (2.90 sec)
Deployed gproxy triggers (1.10 sec)
  https://gproxy.zhaoyatao.workers.dev
Current Version ID: ed4f0b2c-86c1-410b-8e49-4704a2969c60

Cloudflare collects anonymous telemetry about your usage of Wrangler. Learn more at https://github.com/cloudflare/workers-sdk/tree/main/packages/wrangler/telemetry.md

 ⛅️ wrangler 4.177.0
────────────────────
🌀 Creating the secret for the Worker "gproxy"
✨ Success! Uploaded secret PASSWORD
```
