package com.hmdp.service;

import com.hmdp.dto.Result;
import com.hmdp.entity.Follow;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author cheng-light
 * @since 2026-11-3
 */
public interface IFollowService extends IService<Follow> {

    /**
     * 关注用户
     *
     * @param followUserId 关注用户id
     * @param isFollow 是否关注
     * @return 关注结果
     */
    Result follow(Long followUserId, Boolean isFollow);

    /**
     * 查询是否关注
     *
     * @param followUserId 关注用户id
     * @return 是否关注
     */
    Result isFollow(Long followUserId);

    /**
     * 查询关注的探店博文
     *
     * @param id 关注用户id
     * @return 关注的探店博文列表
     */
    Result followCommons(Long id);
}
