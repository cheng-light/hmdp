package com.hmdp.service;

import com.hmdp.dto.Result;
import com.hmdp.entity.Blog;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface IBlogService extends IService<Blog> {

    /**
     * 查询热门探店博文
     *
     * @param current 当前页
     * @return 热门探店博文列表
     */
    Result queryHotBlog(Integer current);

    /**
     * 根据id查询探店博文
     *
     * @param id 探店博文id
     * @return 探店博文
     */
    Result queryBlogById(Long id);

    /**
     * 点赞探店博文
     *
     * @param id 探店博文id
     * @return 点赞结果
     */
    Result likeBlog(Long id);

    /**
     * 查询探店博文点赞数
     *
     * @param id 探店博文id
     * @return 点赞数
     */
    Result queryBlogLikes(Long id);

    /**
     * 保存探店博文
     *
     * @param blog 探店博文
     * @return 探店博文id
     */
    Result saveBlog(Blog blog);

    /**
     * 查询关注的探店博文
     *
     * @param max 最大时间戳
     * @param offset 偏移量
     * @return 关注的探店博文列表
     */
    Result queryBlogOfFollow(Long max, Integer offset);
}
