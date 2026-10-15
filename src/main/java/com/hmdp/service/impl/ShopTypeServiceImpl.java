package com.hmdp.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.dto.Result;
import com.hmdp.entity.ShopType;
import com.hmdp.mapper.ShopTypeMapper;
import com.hmdp.service.IShopTypeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisConstants;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author cheng-light
 * @since 2026-10-15
 */
@Service
public class ShopTypeServiceImpl extends ServiceImpl<ShopTypeMapper, ShopType> implements IShopTypeService {
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public Result queryTypeList() {
        String key = RedisConstants.CACHE_SHOP_TYPE_KEY;
        // 1.查缓存（一个 JSON 一个类型）
        List<String> shopTypeJson = stringRedisTemplate.opsForList().range(key, 0, -1);
        // 2.命中 → 解析后返回（缓存里已是 sort 升序，无需再排序）
        if (CollUtil.isNotEmpty(shopTypeJson)) {
            List<ShopType> shopTypes = shopTypeJson.stream()
                    .map(json -> JSONUtil.toBean(json, ShopType.class))
                    .collect(Collectors.toList());
            return Result.ok(shopTypes);
        }
        // 3.未命中 → 查库
        List<ShopType> shopTypes = query().orderByAsc("sort").list();
        // 4.判空
        if (CollUtil.isEmpty(shopTypes)) {
            return Result.fail("商户类型不存在！");
        }
        // 5.对象转JSON，写缓存
        List<String> shopTypesJson = shopTypes.stream()
                .map(shopType -> JSONUtil.toJsonStr(shopType))
                .collect(Collectors.toList());
        stringRedisTemplate.opsForList().rightPushAll(key, shopTypesJson);
        stringRedisTemplate.expire(key, RedisConstants.CACHE_SHOP_TYPE_TTL, TimeUnit.MINUTES);
        // 6.返回
        return Result.ok(shopTypes);
    }
}

