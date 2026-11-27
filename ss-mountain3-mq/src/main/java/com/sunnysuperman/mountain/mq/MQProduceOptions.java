package com.sunnysuperman.mountain.mq;

import java.util.Properties;

/**
 * 消息发送选项
 */
public class MQProduceOptions {
    private String tag;

    private Long deliveryTime;

    private Properties headers;

    private Boolean sync;

    private int maxAttempts;

    public MQProduceOptions setTag(String tag) {
        this.tag = tag;
        return this;
    }

    /** 设置绝对投递时间，单位为 Unix 毫秒时间戳。 */
    public MQProduceOptions setDeliveryTime(Long deliveryTime) {
        this.deliveryTime = deliveryTime;
        return this;
    }

    public MQProduceOptions setHeaders(Properties headers) {
        this.headers = headers;
        return this;
    }

    public MQProduceOptions setSync(Boolean sync) {
        this.sync = sync;
        return this;
    }

    public MQProduceOptions setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
        return this;
    }

    public String getTag() {
        return tag;
    }

    public Long getDeliveryTime() {
        return deliveryTime;
    }

    public Properties getHeaders() {
        return headers;
    }

    public Boolean getSync() {
        return sync;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }
}
