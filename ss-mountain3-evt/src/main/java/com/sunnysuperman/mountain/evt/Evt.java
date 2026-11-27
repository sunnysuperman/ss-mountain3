package com.sunnysuperman.mountain.evt;

import java.util.concurrent.TimeUnit;

import com.sunnysuperman.mountain.lang.utils.Num;
import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.lang.utils.Types;
import com.sunnysuperman.mountain.repository.annotation.Column;
import com.sunnysuperman.mountain.repository.annotation.Id;
import com.sunnysuperman.mountain.repository.annotation.IdStrategy;
import com.sunnysuperman.mountain.repository.annotation.Index;
import com.sunnysuperman.mountain.repository.annotation.Table;
import com.sunnysuperman.mountain.repository.annotation.VersionControl;

@Table(name = Str.EMPTY, indexes = { @Index(columns = { "_scheduled_time" }) })
public abstract class Evt {
    @Id(strategy = IdStrategy.INCREMENT)
    @Column
    private Long id;

    @VersionControl
    @Column(comment = "版本号")
    private Long version;

    @Column(updatable = false, nullable = false, comment = "创建时间")
    private Long createdDate;

    @Column(nullable = false, comment = "修改时间")
    private Long updatedDate;

    @Column(nullable = false, converter = EvtScheduledTimeConverter.class, columnDefinition = {
            "`scheduled_time` BIGINT NOT NULL COMMENT '预约执行时间'",
            "`_scheduled_time` VARCHAR(38) NOT NULL COMMENT '预约执行时间(排序用)'" })
    private Long scheduledTime;

    @Column(nullable = false, comment = "已执行次数")
    private Integer times;

    @Column(updatable = false, length = 3000, comment = "错误消息")
    private String errMsg;

    protected Evt() {
        super();
    }

    protected Evt(Long id) {
        super();
        this.id = id;
    }

    public static <T extends Evt> T of(Class<T> clazz) {
        T instance = Types.newInstance(clazz);
        instance.setVersion(Num.LONG_1);
        instance.setCreatedDate(System.currentTimeMillis());
        instance.setUpdatedDate(instance.getCreatedDate());
        instance.setScheduledTime(instance.getCreatedDate());
        instance.setTimes(0);
        return instance;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Long getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(Long createdDate) {
        this.createdDate = createdDate;
    }

    public Long getUpdatedDate() {
        return updatedDate;
    }

    public void setUpdatedDate(Long updatedDate) {
        this.updatedDate = updatedDate;
    }

    public Long getScheduledTime() {
        return scheduledTime;
    }

    public void setScheduledTime(Long scheduledTime) {
        this.scheduledTime = scheduledTime;
    }

    public Integer getTimes() {
        return times;
    }

    public void setTimes(Integer times) {
        this.times = times;
    }

    public String getErrMsg() {
        return errMsg;
    }

    public void setErrMsg(String errMsg) {
        this.errMsg = errMsg;
    }

    protected Long computeScheduledTime(int times, Long updatedDate) {
        if (times <= 3) {
            return updatedDate + TimeUnit.MINUTES.toMillis(times);
        } else if (times <= 8) {
            return updatedDate + TimeUnit.MINUTES.toMillis(10);
        } else if (times <= 10) {
            return updatedDate + TimeUnit.HOURS.toMillis(1);
        } else {
            return updatedDate + TimeUnit.HOURS.toMillis(8);
        }
    }

    boolean scheduleNext() {
        return scheduleNext(null);
    }

    boolean scheduleNext(Long scheduledTime) {
        updatedDate = System.currentTimeMillis();
        times++;
        // 预约下次时间
        if (scheduledTime == null) {
            this.scheduledTime = computeScheduledTime(times, updatedDate);
        } else {
            this.scheduledTime = scheduledTime;
        }
        return this.scheduledTime != null;
    }
}
