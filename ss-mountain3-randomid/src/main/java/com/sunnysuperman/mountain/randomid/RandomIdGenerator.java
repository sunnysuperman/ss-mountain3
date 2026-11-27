package com.sunnysuperman.mountain.randomid;

import java.time.Instant;
import java.time.ZonedDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.cache.redis.RedisCacheFactory;
import com.sunnysuperman.mountain.cache.redis.RedisClient;
import com.sunnysuperman.mountain.lang.utils.Dates;
import com.sunnysuperman.mountain.lang.utils.Num;
import com.sunnysuperman.mountain.lang.utils.ProcessUtil;
import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.lock.LockHelper;
import com.sunnysuperman.mountain.randomid.repository.RandomIdRepository;

/**
 * 随机算法： 按天随机数 = 分段数 + 随机数(最多4位) 如9位的按天随机数 = 5位分段数(Segment) + 4位分段随机数(Random)
 * 分段数: 从0开始到最大分段数，然后打乱，按天持久化存储 分段随机数: 实时生成 拼接分段数和分段随机数:
 * Segment和Random交叉拼接，避免分段数被肉眼甄别，详见RandomIdUtils.concat
 *
 * 生成随机数步骤: 1.系统启动时或定时任务生成(renew)
 * 2.取出指定数量(M)的分段数，然后实时生成指定数量(N)的分段随机数，拼接分段数+分段随机数，得到M*N个随机数 3.写入缓存(Cache)
 * 4.如果可用随机数低于指定数量，告警
 *
 * 取随机数步骤: 1.直接从缓存里随机取，如果有直接返回 2.如果缓存里随机数不够，则调用生成函数生成
 *
 **/
public class RandomIdGenerator {
    private static final Logger LOG = LoggerFactory.getLogger(RandomIdGenerator.class);

    private RandomIdGeneratorConfig config;

    private LockHelper lockHelper;

    private RedisClient redisClient;

    private String cacheKeyPrefix;

    public RandomIdGenerator(RandomIdGeneratorConfig config, LockHelper lockHelper, RedisCacheFactory cacheFactory) {
        config.validate();
        this.config = config;
        this.lockHelper = lockHelper;
        redisClient = new RedisClient(cacheFactory.getPool());
        cacheKeyPrefix = Str.nullToEmpty(cacheFactory.getPrefix()) + "commons_randomid_" + config.getName() + "_";
    }

    public String generate() {
        Instant date = Instant.now();
        String key = getCacheKey(date);
        for (int i = 1; i <= 3; i++) {
            try {
                String value = redisClient.spop(key);
                if (value != null) {
                    return value;
                }
                renew(null);
            } catch (Exception ex) {
                LOG.error("[ss-mountain-randomid] Random ID generation failed", ex);
            }
            ProcessUtil.sleep(500);
        }
        return null;
    }

    public void refresh() {
        renew(null);
        deleteExpired();
    }

    public void refreshNextDay() {
        renew(Dates.addDays(Instant.now(), 1));
    }

    private void deleteExpired() {
        ZonedDateTime now = ZonedDateTime.now(Dates.DEFAULT_ZONE);
        if (now.getHour() >= 1) {
            String key = getCacheKey(now.minusDays(1).toInstant());
            boolean deleted = redisClient.del(key);
            if (deleted && LOG.isWarnEnabled()) {
                LOG.warn(message("Removed IDs that expired yesterday"));
            }
        }
    }

    private void renew(Instant d) {
        lockHelper.tryLock(RandomIdLockKey.GENERATE, config.getName(), () -> {
            Instant date = d == null ? Instant.now() : d;
            String cacheKey = getCacheKey(date);
            LOG.info(message("Refreshing " + cacheKey));
            long remainingNum = redisClient.scard(cacheKey);
            // 如果存量ID数大于指定量就不生成了
            if (remainingNum >= config.getMinNum()) {
                LOG.info(
                        message("Available IDs already meet the minimum: " + remainingNum + ">=" + config.getMinNum()));
                return;
            }
            RandomIdRepository idRepo = config.getIdRepository();
            // 随机数位数
            int randomBits = getRandomBitsNum();
            // 随机数一次取几个
            int randomBatchNum = (int) Math.pow(10, randomBits);
            // 分段位数
            int segmentBits = config.getLength() - randomBits;
            // 一次取几个分段
            int segmentsNum = (int) Math.ceil(((double) config.getMinNum() - remainingNum) / randomBatchNum);
            if (segmentsNum < 1) {
                segmentsNum = 1;
            }
            PopSegmentsResult popResult = idRepo.popSegments(segmentBits, segmentsNum, date);
            int addedNum = 0;
            for (String segment : popResult.getSegments()) {
                String[] values = new String[randomBatchNum];
                for (int i = 0; i < randomBatchNum; i++) {
                    values[i] = RandomIdUtils.concat(segment, Num.pad(i, randomBits));
                }
                redisClient.sadd(cacheKey, values);
                addedNum += values.length;
                // 释放当前批次的数组引用。
                values = null;
            }
            LOG.info(message("Generated " + addedNum + " IDs for " + cacheKey));
            // 如果可用随机数低于指定数量，告警
            alarmIfNecessary(popResult);
        }, 0, 180);
    }

    private void alarmIfNecessary(PopSegmentsResult popResult) {
        // 剩余可用随机数数量 = 分段数数量 * 分段随机数位数
        // 小于50%时需要报警
        if (popResult.getRemainingNum() * Math.pow(10, getRandomBitsNum()) <= Math.pow(10, config.getLength()) * 0.5) {
            String msg = "Available IDs are below 50% of capacity";
            if (LOG.isWarnEnabled()) {
                LOG.warn(message(msg));
            }
            if (config.getAlarm() != null) {
                config.getAlarm().onMessage(msg);
            }
        }
    }

    private String message(String msg) {
        return String.format("[ss-mountain-randomid] Generator %s: %s", config.getName(), msg);
    }

    private String getCacheKey(Instant date) {
        int day = RandomIdUtils.date2day(date);
        return cacheKeyPrefix + day;
    }

    private int getRandomBitsNum() {
        return Math.min(config.getLength() - 1, 4);
    }
}
