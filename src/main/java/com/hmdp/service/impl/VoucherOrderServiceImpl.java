package com.hmdp.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.hmdp.dto.Result;
import com.hmdp.entity.SeckillVoucher;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.mapper.VoucherOrderMapper;
import com.hmdp.service.ISeckillVoucherService;
import com.hmdp.service.IVoucherOrderService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisIdWorker;
import com.hmdp.utils.UserHolder;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.aop.framework.AopContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author cheng-light
 * @since 2026-10-18
 */
@Slf4j
@Service
public class VoucherOrderServiceImpl extends ServiceImpl<VoucherOrderMapper, VoucherOrder> implements IVoucherOrderService {
    @Autowired
    private ISeckillVoucherService seckillVoucherService;

    @Autowired
    private RedisIdWorker redisIdWorker;

    @Resource
    private RedissonClient redissonClient;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private ApplicationContext applicationContext;

    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;

    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(new ClassPathResource("seckill.lua"));
        SECKILL_SCRIPT.setResultType(Long.class);
    }

    // 异步处理线程池
    private static final ExecutorService SECKILL_ORDER_EXECUTOR = Executors.newSingleThreadExecutor();

    // ===== 版本一：内存阻塞队列（已注释） =====
    // private final BlockingQueue<VoucherOrder> orderTasks = new ArrayBlockingQueue<>(1024 * 1024);

    // 请求线程中获取的代理对象，供异步线程调用事务方法
    private IVoucherOrderService proxy;

    @PostConstruct
    private void init() {
        // ===== 版本一：内存阻塞队列（已注释） =====
        // SECKILL_ORDER_EXECUTOR.submit(new VoucherOrderHandler());

        // ===== 版本二：Redis Stream（当前启用） =====
        // 创建消费者组，stream 不存在时会自动创建（MKSTREAM）
        try {
            stringRedisTemplate.opsForStream().createGroup(
                    "stream.orders", ReadOffset.from("0"), "g1");
        } catch (Exception ignored) {
            // BUSYGROUP：消费者组已存在
        }
        SECKILL_ORDER_EXECUTOR.submit(new VoucherOrderHandlerStream());
    }

    /*
     * 版本一：从内存阻塞队列取订单（已注释，保留作对比）
     */
    /*
    private class VoucherOrderHandler implements Runnable {
        @Override
        public void run() {
            while (true) {
                try {
                    VoucherOrder voucherOrder = orderTasks.take();
                    handleVoucherOrder(voucherOrder);
                } catch (Exception e) {
                    log.error("处理订单异常", e);
                }
            }
        }
    }
    */

    /**
     * 版本二：Redis Stream 消费者
     */
    private class VoucherOrderHandlerStream implements Runnable {
        private static final String QUEUE_NAME = "stream.orders";
        private static final String GROUP_NAME = "g1";
        private static final String CONSUMER_NAME = "c1";

        /**
         * 消费者线程
         */
        @Override
        public void run() {
            // 启动时先把上次未 ACK 的历史消息处理掉
            handlePendingList();

            while (true) {
                try {
                    // 1.读新消息：> 表示还没投递给组内消费者的消息
                    List<MapRecord<String, Object, Object>> list = stringRedisTemplate.opsForStream().read(
                            Consumer.from(GROUP_NAME, CONSUMER_NAME),
                            StreamReadOptions.empty().count(1).block(Duration.ofSeconds(2)),
                            StreamOffset.create(QUEUE_NAME, ReadOffset.lastConsumed()));
                    if (list == null || list.isEmpty()) {
                        continue;
                    }
                    MapRecord<String, Object, Object> record = list.get(0);
                    VoucherOrder voucherOrder = parseOrder(record);
                    if (handleVoucherOrder(voucherOrder)) {
                        // 处理成功（或确定性的业务失败）才确认消息
                        stringRedisTemplate.opsForStream().acknowledge(
                                QUEUE_NAME, GROUP_NAME, record.getId());
                    } else {
                        // 处理失败，交给 pending 列表重试
                        handlePendingList();
                    }
                } catch (Exception e) {
                    log.error("处理订单异常", e);
                    handlePendingList();
                }
            }
        }

        /**
         * 处理 pending 列表：读取已投递给当前消费者、但还未 ACK 的消息
         */
        private void handlePendingList() {
            while (true) {
                try {
                    List<MapRecord<String, Object, Object>> list = stringRedisTemplate.opsForStream().read(
                            Consumer.from(GROUP_NAME, CONSUMER_NAME),
                            StreamReadOptions.empty().count(1),
                            StreamOffset.create(QUEUE_NAME, ReadOffset.from("0")));
                    if (list == null || list.isEmpty()) {
                        break;
                    }
                    MapRecord<String, Object, Object> record = list.get(0);
                    VoucherOrder voucherOrder = parseOrder(record);
                    if (handleVoucherOrder(voucherOrder)) {
                        stringRedisTemplate.opsForStream().acknowledge(
                                QUEUE_NAME, GROUP_NAME, record.getId());
                    } else {
                        // 暂时处理不了，稍后重试
                        Thread.sleep(20);
                    }
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    log.error("处理 pending 订单异常", e);
                    try {
                        Thread.sleep(20);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        /**
         * 解析订单记录为实体
         */
        private VoucherOrder parseOrder(MapRecord<String, Object, Object> record) {
            Map<Object, Object> value = record.getValue();
            return new VoucherOrder()
                    .setId(Long.valueOf(String.valueOf(value.get("id"))))
                    .setUserId(Long.valueOf(String.valueOf(value.get("userId"))))
                    .setVoucherId(Long.valueOf(String.valueOf(value.get("voucherId"))));
        }
    }

    /**
     * 消费线程里真正落库的逻辑
     *
     * @return true 表示消息可以 ACK（成功或确定的业务失败）
     *         false 表示暂时失败，应保留在 pending 列表重试
     */
    private boolean handleVoucherOrder(VoucherOrder voucherOrder) {
        // Stream 版启动时可能还没有请求进来，proxy 尚未赋值
        if (proxy == null) {
            proxy = applicationContext.getBean(IVoucherOrderService.class);
        }
        Long userId = voucherOrder.getUserId();
        RLock redisLock = redissonClient.getLock(
                "lock:order:" + userId + ":" + voucherOrder.getVoucherId());
        boolean isLock = redisLock.tryLock();
        if (!isLock) {
            log.error("不允许重复下单！orderId={}", voucherOrder.getId());
            return false;
        }
        try {
            // 通过代理调用，保证 @Transactional 生效
            Result result = proxy.createVoucherOrder(voucherOrder);
            if (!Boolean.TRUE.equals(result.getSuccess())) {
                // 业务失败（重复下单/库存不足），重试没有意义，记录后 ACK
                log.error("订单处理失败，orderId={}，原因={}", voucherOrder.getId(), result.getErrorMsg());
            }
            return true;
        } catch (Exception e) {
            log.error("订单处理异常，稍后重试，orderId={}", voucherOrder.getId(), e);
            return false;
        } finally {
            if (redisLock.isHeldByCurrentThread()) {
                redisLock.unlock();
            }
        }
    }

    /**
     * 秒杀下单
     */
    @Override
    public Result seckillVoucher(Long voucherId) {
        Long userId = UserHolder.getUser().getId();
        long orderId = redisIdWorker.nextId("order");

        // 在请求线程里获取代理，供异步线程使用
        proxy = (IVoucherOrderService) AopContext.currentProxy();

        // 1.执行 Lua：Redis 判断库存、一人一单，扣减库存，并 XADD 到 stream.orders
        Long result = stringRedisTemplate.execute(
                SECKILL_SCRIPT,
                Collections.emptyList(),
                voucherId.toString(), userId.toString(), String.valueOf(orderId)
        );
        int r = result.intValue();
        if (r != 0) {
            if (r == 1) {
                return Result.fail("库存不足");
            }
            if (r == 2) {
                return Result.fail("不能重复下单");
            }
            return Result.fail("库存未初始化");
        }

        // 2.版本一（内存队列）需要在这里 orderTasks.add(...)
        //   版本二（Redis Stream）不需要，Lua 里的 xadd 已经写入 stream.orders

        // 3.返回订单id
        return Result.ok(orderId);
    }

    /*
     * 旧的同步版本，保留作对比。
     * 注意：createVoucherOrder 已改为接收 VoucherOrder，恢复这段代码时需要自行适配。
     */
    /*@Override
    public Result seckillVoucher(Long voucherId) {
        // 1.查询优惠券
        SeckillVoucher voucher = seckillVoucherService.getById(voucherId);
        if (voucher == null) {
            return Result.fail("优惠券不存在");
        }
        // 2.判断秒杀是否开始
        if (voucher.getBeginTime().isAfter(LocalDateTime.now())) {
            return Result.fail("秒杀尚未开始！");
        }
        // 3.判断秒杀是否已经结束
        if (voucher.getEndTime().isBefore(LocalDateTime.now())) {
            return Result.fail("秒杀已经结束！");
        }
        // 4.判断库存是否充足
        if (voucher.getStock() < 1) {
            return Result.fail("库存不足！");
        }
        Long userId = UserHolder.getUser().getId();
        RLock lock = redissonClient.getLock("lock:order:" + userId + ":" + voucherId);
        boolean isLock = lock.tryLock();
        if (!isLock) {
            return Result.fail("不允许重复下单");
        }
        try {
            IVoucherOrderService proxy = (IVoucherOrderService) AopContext.currentProxy();
            return proxy.createVoucherOrder(voucherId);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }*/

    @Override
    @Transactional
    public Result createVoucherOrder(VoucherOrder voucherOrder) {
        Long userId = voucherOrder.getUserId();
        Long voucherId = voucherOrder.getVoucherId();

        // 一人一单
        QueryWrapper<VoucherOrder> wrapper = new QueryWrapper<VoucherOrder>()
                .eq("user_id", userId)
                .eq("voucher_id", voucherId);
        if (getOne(wrapper, false) != null) {
            return Result.fail("用户无法重复下单！");
        }

        // 扣减库存，stock > 0 作为乐观锁条件
        boolean flag = seckillVoucherService.update()
                .setSql("stock = stock - 1")
                .eq("voucher_id", voucherId)
                .gt("stock", 0)
                .update();
        if (!flag) {
            return Result.fail("库存不足！");
        }

        // 直接保存消息中传过来的订单，id 与返回给用户的一致
        save(voucherOrder);
        return Result.ok(voucherOrder.getId());
    }
}
