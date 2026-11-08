package com.hmdp.controller;

import cn.hutool.core.util.StrUtil;
import com.hmdp.dto.Result;
import com.hmdp.utils.RedisConstants;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 访客UV统计
 */
@RestController
@RequestMapping("/uv")
public class UvController {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 查询某一天的UV（不传date则查今天）
     * @param date 日期，格式yyyyMMdd
     * @return 去重后的访客数（HyperLogLog估算值）
     */
    @GetMapping
    public Result uv(@RequestParam(value = "date", required = false) String date) {
        LocalDate day;
        if (StrUtil.isBlank(date)) {
            day = LocalDate.now();
        } else {
            try {
                day = LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE);
            } catch (DateTimeParseException e) {
                return Result.fail("日期格式应为yyyyMMdd");
            }
        }
        String uvKey = RedisConstants.UV_KEY + day.format(DateTimeFormatter.BASIC_ISO_DATE);
        Long uv = stringRedisTemplate.opsForHyperLogLog().size(uvKey);
        return Result.ok(uv);
    }
}
