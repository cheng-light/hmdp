package com.hmdp.utils;

public class RedisConstants {
    // 登录验证码（短信验证码）
    public static final String LOGIN_CODE_KEY = "login:code:";
    public static final Long LOGIN_CODE_TTL = 2L; // 验证码有效期 2分钟

    // 登录用户token，保存登录用户信息到Redis
    public static final String LOGIN_USER_KEY = "login:token:";
    public static final Long LOGIN_USER_TTL = 36000L; // 登录token有效期 36000分钟

    // 缓存空值的过期时间，用来解决【缓存穿透】
    public static final Long CACHE_NULL_TTL = 2L; // 缓存空数据 2分钟

    // 商铺缓存
    public static final String CACHE_SHOP_KEY = "cache:shop:";
    public static final Long CACHE_SHOP_TTL = 30L; // 商铺缓存 30分钟

    // 商铺类型缓存（新增）
    public static final String CACHE_SHOP_TYPE_KEY = "cache:shopType:";
    public static final Long CACHE_SHOP_TYPE_TTL = 30L; // 商铺类型缓存 30分钟

    // 分布式锁：锁商铺，解决【缓存击穿】
    public static final String LOCK_SHOP_KEY = "lock:shop:";
    public static final Long LOCK_SHOP_TTL = 10L; // 锁超时时间 10分钟

    // 秒杀库存
    public static final String SECKILL_STOCK_KEY = "seckill:stock:";

    // 博客点赞（Set结构，存点赞用户id）
    public static final String BLOG_LIKED_KEY = "blog:liked:";

    // Feed流推送（消息推送，SortedSet）
    public static final String FEED_KEY = "feed:";

    // 商铺地理位置（Geo数据结构，附近商铺）
    public static final String SHOP_GEO_KEY = "shop:geo:";

    // 用户签到（BitMap，签到打卡）
    public static final String USER_SIGN_KEY = "sign:";

    // 每日访客UV统计（HyperLogLog，登录用户id去重）
    public static final String UV_KEY = "uv:";
    public static final Long UV_TTL = 2L; // UV统计保留 2天
}
