# AuthlibMixin

基于 Ignite Mixin 的 authlib injector。

## 安装

1. 将 `AuthlibMixin-1.0.0.jar` 放入 Ignite 的 `mods/`。
2. 在 `server.properties` 中保留 `online-mode=true`。客户端需使用同一认证服的账号完成登录。
3. 在 `-jar` 前加入 `-Dauthlibmixin.api=认证服的 API endpoint`。

例：
```sh
java -Dauthlibmixin.api=https://auth.example.org/api/yggdrasil -Dignite.locator=paper -Dignite.paper.version=1.21.11 -Dignite.paper.jar=./paper-1.21.11-132.jar -jar ignite.jar --nogui
```

启动时确认日志包含 `Loaded Yggdrasil API`，并核对 `Environment` 中的三个地址。未设置 API 时保留原版行为。已设置 API 但无法读取 metadata、解析公钥或安装配置的密钥集时，服务端初始化会失败。

## JVM 参数

| 参数 | 行为 |
| --- | --- |
| `-Dauthlibmixin.api=...` | 支持 HTTP(S)，省略协议时使用 HTTPS。支持 HTTP 重定向和相对或绝对的 `X-Authlib-Injector-API-Location`。 |
| `-Dauthlibinjector.yggdrasil.prefetched=...` | 使用 UTF-8 metadata JSON 的 Base64 编码，跳过网络发现。此时 API 参数应为最终根地址。 |
| `-Dauthlibinjector.usernameCheck=default` | 跟随 `meta["feature.username_check"]`，默认关闭。开启时沿用 Paper 校验。 |
| `-Dauthlibinjector.mojangNamespace=default` | 默认开启。`meta["feature.no_mojang_namespace"]=true` 会将其关闭。 |
| `-Dauthlibinjector.mojangProxy=socks://host:port` | 只代理 `@mojang` 查询。 |

除第一个传入参数不一样之外其它均与 Authlib-injector 一致。
两个开关都接受 `default`、`enabled` 和 `disabled`。后两者覆盖 metadata。

## 许可

本项目采用 [GNU AGPL v3 或更高版本，Authlib-injector 除外](./LICENSE)。Ignite 模板保留 [MIT 许可](./LICENSE-Ignite)。  
来源和修改说明见 [NOTICE](./NOTICE)。
