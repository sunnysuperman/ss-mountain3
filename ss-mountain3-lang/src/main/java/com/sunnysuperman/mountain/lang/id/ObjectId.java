package com.sunnysuperman.mountain.lang.id;

import java.lang.management.ManagementFactory;
import java.net.NetworkInterface;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Enumeration;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

/**
 * <p>
 * 对象的全局唯一标识符。
 * </p>
 *
 * <p>
 * 共 12 个字节，分布如下：
 * </p>
 * <table border="1">
 * <caption>ObjectId 字节布局</caption>
 * <tr>
 * <td>0</td>
 * <td>1</td>
 * <td>2</td>
 * <td>3</td>
 * <td>4</td>
 * <td>5</td>
 * <td>6</td>
 * <td>7</td>
 * <td>8</td>
 * <td>9</td>
 * <td>10</td>
 * <td>11</td>
 * </tr>
 * <tr>
 * <td colspan="4">时间</td>
 * <td colspan="3">机器标识</td>
 * <td colspan="2">进程标识</td>
 * <td colspan="3">递增序号</td>
 * </tr>
 * </table>
 *
 * <p>
 * 本类的实例不可变。
 * </p>
 *
 * @see <a href=
 *      "https://www.mongodb.com/docs/manual/reference/method/objectid/">MongoDB
 *      ObjectId</a>
 */
public final class ObjectId implements Comparable<ObjectId> {
    private static final Logger LOGGER = LoggerFactory.getLogger(ObjectId.class);

    private static final int LOW_ORDER_THREE_BYTES = 0x00ffffff;

    private static final int MACHINE_IDENTIFIER;

    private static final short PROCESS_IDENTIFIER;

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final AtomicInteger NEXT_COUNTER = new AtomicInteger(
            ByteBuffer.wrap(SecureRandom.getSeed(Integer.BYTES)).getInt());

    private static final char[] HEX_CHARS = new char[] { '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b',
            'c', 'd', 'e', 'f' };

    private final int timestamp;

    private final int machineIdentifier;

    private final short processIdentifier;

    private final int counter;

    static {
        try {
            MACHINE_IDENTIFIER = createMachineIdentifier();
            PROCESS_IDENTIFIER = createProcessIdentifier();
        } catch (Exception e) {
            throw new UnexpectedException(e);
        }
    }

    public ObjectId() {
        this(System.currentTimeMillis(), MACHINE_IDENTIFIER, PROCESS_IDENTIFIER, NEXT_COUNTER.getAndIncrement(), false);
    }

    public ObjectId(final AtomicInteger counter) {
        this(System.currentTimeMillis(), MACHINE_IDENTIFIER, PROCESS_IDENTIFIER, counter.getAndIncrement(), false);
    }

    public ObjectId(final long timestamp) {
        this(timestamp, MACHINE_IDENTIFIER, PROCESS_IDENTIFIER, NEXT_COUNTER.getAndIncrement(), false);
    }

    public ObjectId(final long timestamp, final AtomicInteger counter) {
        this(timestamp, MACHINE_IDENTIFIER, PROCESS_IDENTIFIER, counter.getAndIncrement(), false);
    }

    public ObjectId(final long timestamp, final int machineIdentifier, final short processIdentifier,
            final int counter) {
        this(timestamp, machineIdentifier, processIdentifier, counter, true);
    }

    public ObjectId(final String hexString) {
        this(parseHexString(hexString));
    }

    public ObjectId(final byte[] bytes) {
        if (bytes == null) {
            throw new IllegalArgumentException();
        }
        if (bytes.length != 12) {
            throw new IllegalArgumentException("need 12 bytes");
        }

        timestamp = makeInt(bytes[0], bytes[1], bytes[2], bytes[3]);
        machineIdentifier = makeInt((byte) 0, bytes[4], bytes[5], bytes[6]);
        processIdentifier = (short) makeInt((byte) 0, (byte) 0, bytes[7], bytes[8]);
        counter = makeInt((byte) 0, bytes[9], bytes[10], bytes[11]);
    }

    private ObjectId(final long timestamp, final int machineIdentifier, final short processIdentifier,
            final int counter, final boolean checkCounter) {
        if ((machineIdentifier & 0xff000000) != 0) {
            throw new IllegalArgumentException(
                    "The machine identifier must be between 0 and 16777215 (it must fit in three bytes).");
        }
        if (checkCounter && ((counter & 0xff000000) != 0)) {
            throw new IllegalArgumentException(
                    "The counter must be between 0 and 16777215 (it must fit in three bytes).");
        }
        this.timestamp = (int) (timestamp / 1000);
        this.machineIdentifier = machineIdentifier;
        this.processIdentifier = processIdentifier;
        this.counter = counter & LOW_ORDER_THREE_BYTES;
    }

    public static ObjectId get() {
        return new ObjectId();
    }

    public static boolean isValid(final String hexString) {
        if (hexString == null) {
            throw new IllegalArgumentException();
        }

        int len = hexString.length();
        if (len != 24) {
            return false;
        }

        boolean valid = true;
        for (int i = 0; i < len && valid; i++) {
            char c = hexString.charAt(i);
            valid = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
        }
        return valid;

    }

    public byte[] toByteArray() {
        byte[] bytes = new byte[12];
        bytes[0] = int3(timestamp);
        bytes[1] = int2(timestamp);
        bytes[2] = int1(timestamp);
        bytes[3] = int0(timestamp);
        bytes[4] = int2(machineIdentifier);
        bytes[5] = int1(machineIdentifier);
        bytes[6] = int0(machineIdentifier);
        bytes[7] = short1(processIdentifier);
        bytes[8] = short0(processIdentifier);
        bytes[9] = int2(counter);
        bytes[10] = int1(counter);
        bytes[11] = int0(counter);
        return bytes;
    }

    public String toHexString() {
        char[] chars = new char[24];
        int i = 0;
        for (byte b : toByteArray()) {
            chars[i++] = HEX_CHARS[b >> 4 & 0xF];
            chars[i++] = HEX_CHARS[b & 0xF];
        }
        return new String(chars);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }

        ObjectId objectId = (ObjectId) o;

        if (counter != objectId.counter) {
            return false;
        }
        if (machineIdentifier != objectId.machineIdentifier) {
            return false;
        }
        if (processIdentifier != objectId.processIdentifier) {
            return false;
        }
        return timestamp == objectId.timestamp;
    }

    @Override
    public int hashCode() {
        int result = timestamp;
        result = 31 * result + machineIdentifier;
        result = 31 * result + processIdentifier;
        result = 31 * result + counter;
        return result;
    }

    @Override
    public int compareTo(final ObjectId other) {
        if (other == null) {
            throw new NullPointerException();
        }

        byte[] byteArray = toByteArray();
        byte[] otherByteArray = other.toByteArray();
        for (int i = 0; i < 12; i++) {
            if (byteArray[i] != otherByteArray[i]) {
                return ((byteArray[i] & 0xff) < (otherByteArray[i] & 0xff)) ? -1 : 1;
            }
        }
        return 0;
    }

    @Override
    public String toString() {
        return toHexString();
    }

    public static int getGeneratedMachineIdentifier() {
        return MACHINE_IDENTIFIER;
    }

    public static int getGeneratedProcessIdentifier() {
        return PROCESS_IDENTIFIER;
    }

    public static int getCurrentCounter() {
        return NEXT_COUNTER.get();
    }

    public int getTimestamp() {
        return timestamp;
    }

    public int getMachineIdentifier() {
        return machineIdentifier;
    }

    public short getProcessIdentifier() {
        return processIdentifier;
    }

    public int getCounter() {
        return counter;
    }

    public Instant getDate() {
        return Instant.ofEpochMilli(timestamp * 1000L);
    }

    /**
     * 检查字符串是否符合 {@code ObjectId} 格式。
     *
     * @param hexString 待检查的 ObjectId 字符串。
     * @return 是否符合对象标识格式。
     * @throws IllegalArgumentException 当 hexString 为 null 时抛出。
     */

    // 创建进程标识。同一进程内的不同类加载器
    // 不需要各自使用不同的进程标识。

    // 本类使用大端序辅助方法，因为 BSON 中的其他数字
    // 默认采用小端序。

    private static int createMachineIdentifier() {
        // 根据网卡信息生成两字节机器标识。
        int machinePiece;
        try {
            StringBuilder sb = new StringBuilder();
            Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces();
            while (e.hasMoreElements()) {
                NetworkInterface ni = e.nextElement();
                sb.append(ni.toString());
                byte[] mac = ni.getHardwareAddress();
                if (mac != null && mac.length >= 6) {
                    ByteBuffer bb = ByteBuffer.wrap(mac);
                    sb.append(bb.getChar());
                    sb.append(bb.getChar());
                    sb.append(bb.getChar());
                }
            }
            machinePiece = sb.toString().hashCode();
        } catch (Exception t) {
            // 遇到某些 IBM JVM 异常时用随机数作为后备。
            machinePiece = RANDOM.nextInt();
            LOGGER.warn(
                    "[ss-mountain-lang] Failed to get machine identifier from network interface, using random number instead",
                    t);
        }
        machinePiece = machinePiece & LOW_ORDER_THREE_BYTES;
        return machinePiece;
    }

    private static short createProcessIdentifier() {
        short processId;
        try {
            String processName = ManagementFactory.getRuntimeMXBean().getName();
            if (processName.contains("@")) {
                processId = (short) Integer.parseInt(processName.substring(0, processName.indexOf('@')));
            } else {
                processId = (short) ManagementFactory.getRuntimeMXBean().getName().hashCode();
            }

        } catch (Exception t) {
            processId = (short) RANDOM.nextInt();
            LOGGER.warn("[ss-mountain-lang] Failed to get process identifier from JMX, using random number instead", t);
        }

        return processId;
    }

    private static byte[] parseHexString(final String s) {
        if (!isValid(s)) {
            throw new IllegalArgumentException("invalid hexadecimal representation of an ObjectId: [" + s + "]");
        }

        byte[] b = new byte[12];
        for (int i = 0; i < b.length; i++) {
            b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        }
        return b;
    }

    private static int makeInt(final byte b3, final byte b2, final byte b1, final byte b0) {
        // CHECKSTYLE:OFF
        return (b3 << 24) | ((b2 & 0xff) << 16) | ((b1 & 0xff) << 8) | (b0 & 0xff);
        // CHECKSTYLE:ON
    }

    private static byte int3(final int x) {
        return (byte) (x >> 24);
    }

    private static byte int2(final int x) {
        return (byte) (x >> 16);
    }

    private static byte int1(final int x) {
        return (byte) (x >> 8);
    }

    private static byte int0(final int x) {
        return (byte) x;
    }

    private static byte short1(final short x) {
        return (byte) (x >> 8);
    }

    private static byte short0(final short x) {
        return (byte) x;
    }
}
