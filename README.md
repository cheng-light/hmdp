# 黑马点评（hm-dianping）

基于 Spring Boot 的本地生活点评类学习项目（跟随黑马程序员《黑马点评》课程完成），涵盖登录鉴权、店铺缓存、优惠券秒杀、社交互动等核心功能，重点实践 Redis 的典型应用场景。

## 技术栈

- Java 8、Spring Boot 2.3.12
- MyBatis-Plus 3.4.3
- MySQL 8.0
- Redis（Spring Data Redis / Lettuce 6.1.6、Redisson 3.13.6）
- Hutool 5.7.17、Lombok
- JMeter（压测）

## 功能

- **用户登录**：短信验证码登录、Redis Token 会话、双层拦截器自动续期、退出登录、图片上传
- **商户查询**：按类型查询、店铺信息缓存（解决缓存穿透、击穿、雪崩）、Geo 附近商铺
- **探店笔记**：发布与浏览、点赞、个人主页
- **好友关注**：关注 / 取关、共同关注
- **优惠券秒杀**：全局唯一 ID、自研 Redis 分布式锁、Redisson 分布式锁、Lua 脚本原子校验、Redis 消息队列异步下单、一人一单
- **UV 统计**：基于 HyperLogLog

## 运行

环境要求：JDK 8、Maven 3.6+、MySQL 8、Redis（前端页面与图片需要 Nginx，配合静态资源使用）。

1. 将 `src/main/resources/db/hmdp.sql` 导入 MySQL，库名 `hmdp`。
2. 配置数据库与 Redis 连接。项目默认激活 `local` profile，新建 `src/main/resources/application-local.yaml`（已在 `.gitignore` 中忽略）：

   ```yaml
   spring:
     datasource:
       password: 你的MySQL密码
     redis:
       host: 你的Redis地址
       password: 你的Redis密码
   hmdp:
     image-upload-dir: 图片上传目录（如 Nginx 的 html/hmdp/imgs/ 绝对路径）
   ```

   也可以不建文件，改用环境变量 `MYSQL_HOST`、`MYSQL_PORT`、`MYSQL_USERNAME`、`MYSQL_PASSWORD`、`REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD`、`HMDP_IMAGE_UPLOAD_DIR` 覆盖默认值（默认 `127.0.0.1`、`root`、无密码、上传目录 `./imgs/`）。
3. 启动 `HmDianPingApplication` 或执行 `mvn spring-boot:run`，服务端口 `8081`。

## 文档与压测

- 学习笔记：[docs/学习笔记.md](docs/学习笔记.md)
- 秒杀压测计划：[docs/jmeter/seckill-200.jmx](docs/jmeter/seckill-200.jmx)
