package com.itxinfei.eldercare.job;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.json.JSONUtil;
import com.google.common.collect.Lists;
import com.itxinfei.eldercare.constant.Constants;
import com.itxinfei.eldercare.entity.AlertRule;
import com.itxinfei.eldercare.entity.DeviceData;
import com.itxinfei.eldercare.mapper.AlertRuleMapper;
import com.itxinfei.eldercare.mapper.DeviceDataMapper;
import com.itxinfei.eldercare.mapper.DeviceMapper;
import com.itxinfei.eldercare.properties.AliIoTConfigProperties;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.vo.DeviceDataVo;
import com.itxinfei.eldercare.vo.DeviceVo;
import com.itxinfei.eldercare.websocket.WebSocketServer;
import org.apache.commons.codec.binary.Base64;
import org.apache.qpid.jms.JmsConnection;
import org.apache.qpid.jms.JmsConnectionListener;
import org.apache.qpid.jms.message.JmsInboundMessageDispatch;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import jakarta.annotation.PreDestroy;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import jakarta.jms.*;
import javax.naming.Context;
import javax.naming.InitialContext;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.lang.management.ManagementFactory;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class AmqpClient implements ApplicationRunner {
    private final static Logger logger = LoggerFactory.getLogger(AmqpClient.class);


    private static final String GREATER_THAN_OR_EQUAL = ">=";
    private static final String LESS_THAN = "<";

    /**
     * 告警沉默周期默认值（分钟）
     */
    private static final int DEFAULT_SILENT_MINUTES = 5;

    @Autowired
    private AliIoTConfigProperties aliIoTConfigProperties;

    //控制台服务端订阅中消费组状态页客户端ID一栏将显示clientId参数。
    //建议使用机器UUID、MAC地址、IP等唯一标识等作为clientId。便于您区分识别不同的客户端。
    private static String clientId;

    static {
        try {
            // 修改点：追加进程 PID，避免同一主机多实例部署时 clientId 冲突导致消费组互相踢除
            String pid = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
            clientId = InetAddress.getLocalHost().getHostAddress() + "-" + pid;
        } catch (UnknownHostException e) {
            // 修改点：e.printStackTrace() 改为 SLF4J 日志，避免污染标准输出并保留堆栈
            logger.error("获取本地 IP 失败，clientId 将不含主机地址", e);
        }
    }

    // 指定单个进程启动的连接数
    // 单个连接消费速率有限，请参考使用限制，最大64个连接
    // 连接数和消费速率及rebalance相关，建议每500QPS增加一个连接
    private static int connectionCount = 4;

    // 持有所有连接，便于容器销毁时统一关闭，避免连接泄漏
    private final List<Connection> connections = new ArrayList<>();

    //业务处理异步线程池，线程池参数可以根据您的业务特点调整，或者您也可以用其他异步方式处理接收到的消息。
    @Autowired
    private ExecutorService executorService;

    public void start() throws Exception {
        //参数说明，请参见AMQP客户端接入说明文档。
        for (int i = 0; i < connectionCount; i++) {
            long timeStamp = System.currentTimeMillis();
            //签名方法：支持hmacmd5、hmacsha1和hmacsha256。
            String signMethod = "hmacsha1";

            //userName组装方法，请参见AMQP客户端接入说明文档。
            String userName = clientId + "-" + i + "|authMode=aksign"
                    + ",signMethod=" + signMethod
                    + ",timestamp=" + timeStamp
                    + ",authId=" + aliIoTConfigProperties.getAccessKeyId()
                    + ",iotInstanceId=" + aliIoTConfigProperties.getIotInstanceId()
                    + ",consumerGroupId=" + aliIoTConfigProperties.getConsumerGroupId()
                    + "|";
            //计算签名，password组装方法，请参见AMQP客户端接入说明文档。
            String signContent = "authId=" + aliIoTConfigProperties.getAccessKeyId() + "&timestamp=" + timeStamp;
            String password = doSign(signContent, aliIoTConfigProperties.getAccessKeySecret(), signMethod);
            String connectionUrl = "failover:(amqps://" + aliIoTConfigProperties.getHost() + ":5671?amqp.idleTimeout=80000)"
                    + "?failover.reconnectDelay=30";

            Hashtable<String, String> hashtable = new Hashtable<>();
            hashtable.put("connectionfactory.SBCF", connectionUrl);
            hashtable.put("queue.QUEUE", "default");
            hashtable.put(Context.INITIAL_CONTEXT_FACTORY, "org.apache.qpid.jms.jndi.JmsInitialContextFactory");
            Context context = new InitialContext(hashtable);
            ConnectionFactory cf = (ConnectionFactory) context.lookup("SBCF");
            Destination queue = (Destination) context.lookup("QUEUE");
            // 创建连接。
            Connection connection = cf.createConnection(userName, password);
            connections.add(connection);

            ((JmsConnection) connection).addConnectionListener(myJmsConnectionListener);
            // 创建会话。
            // 修改点：由 AUTO_ACKNOWLEDGE 改为 CLIENT_ACKNOWLEDGE，业务处理成功后再手动 message.acknowledge()，
            // 失败时不予确认，由 Broker 重投，避免设备数据在异常时静默丢失
            Session session = connection.createSession(false, Session.CLIENT_ACKNOWLEDGE);

            connection.start();
            // 创建Receiver连接。
            MessageConsumer consumer = session.createConsumer(queue);
            consumer.setMessageListener(messageListener);
        }

        logger.info("amqp  is started successfully, and will exit after server shutdown ");
    }

    private MessageListener messageListener = message -> {
        try {
            // 修改点：CLIENT_ACKNOWLEDGE 模式下 message.acknowledge() 必须在与消费相同的 session 线程调用，
            // 提交到线程池异步处理会导致跨线程 ack（IllegalStateException / 未定义行为）且无法可靠重投。
            // 改为同步处理（processMessage 内仅做 DB/Redis 写入，耗时可控），保证 ack 语义正确。
            processMessage(message);
        } catch (Exception e) {
            logger.error("processMessage occurs exception ", e);
        }
    };

    @Resource
    private DeviceDataMapper deviceDataMapper;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private AlertRuleMapper alertRuleMapper;

    @Autowired
    private WebSocketServer webSocketServer;

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    /**
     * 在这里处理您收到消息后的具体业务逻辑。
     */
    private void processMessage(Message message) {
        // messageId 提到 try 外声明，便于 catch 块据此做毒消息重试计数
        String messageId = null;
        try {
            byte[] body = message.getBody(byte[].class);
            String content = new String(body);
            String topic = message.getStringProperty("topic");
            messageId = message.getStringProperty("messageId");
            logger.info("receive message"
                    + ",\n topic = " + topic
                    + ",\n messageId = " + messageId
                    + ",\n content = " + content);
            Content c = JSONUtil.toBean(content, Content.class);
            List<DeviceVo> devices = deviceMapper.selectByDeviceIds(Lists.newArrayList(c.getIotId()));
            if (ObjectUtil.isEmpty(devices)) {
                // 修改点：iotId 在本地设备表查不到（脏数据/设备已删除）时直接 ack 丢弃，
                // 否则 CLIENT_ACKNOWLEDGE 模式下消息永不被确认，Broker 会无限重投，占用消费线程形成死循环。
                logger.warn("设备不存在，丢弃消息, iotId={}", c.getIotId());
                message.acknowledge();
                return;
            }
            DeviceVo device = devices.get(0);
            List<DeviceDataVo> list = new ArrayList<>();
            c.getItems().forEach((key, value) -> {
                //过滤上报数据，是否符合报警规则
                Integer status = alertFilter(key, value, c);
                DeviceData build = DeviceData.builder()
                        .alarmTime(LocalDateTimeUtil.of(value.getTime()))
                        .deviceName(c.getDeviceName())
                        .iotId(c.getIotId())
                        .productId(c.getProductKey())
                        .functionName(key)
                        .dataValue(value.getValue() + "")
                        .noteName(device.getNickname())
                        .productName(device.getProductName())
                        .accessLocation(device.getRemark())
                        .status(status + "").build();

                deviceDataMapper.insert(build);

                // 修改点：locationType / deviceDescription 可能为空，原代码会 NPE 或数组越界，加防御判断
                if (Integer.valueOf(2).equals(status) && Integer.valueOf(1).equals(device.getLocationType())) {
                    String deviceDescription = device.getDeviceDescription();
                    if (ObjectUtil.isNotEmpty(deviceDescription)) {
                        // 获取楼层ID
                        String[] strings = deviceDescription.split(",");
                        webSocketServer.sendToAllClient(strings[0]);
                    } else {
                        logger.warn("设备缺少位置描述，无法推送楼层告警, iotId={}", c.getIotId());
                    }
                }

                DeviceDataVo deviceDataVo = BeanUtil.toBean(build, DeviceDataVo.class);
                list.add(deviceDataVo);
            });
            redisTemplate.opsForHash().put(Constants.DEVICE_LASTDATA_CACHE_KEY, c.getIotId(), JSONUtil.toJsonStr(list));
            // 修改点：设备最后数据 Hash 设置整体 TTL（如 24 小时），避免离线/下线设备的历史数据永久占用 Redis 内存导致 OOM；
            // 每次写入刷新过期时间，活跃设备数据持续可用。
            redisTemplate.expire(Constants.DEVICE_LASTDATA_CACHE_KEY, 24, java.util.concurrent.TimeUnit.HOURS);
            // 修改点：业务处理成功后手动确认消息；若上述任一步抛异常则不确认，触发重投（CLIENT_ACKNOWLEDGE 模式）
            message.acknowledge();
            // 处理成功，清理该消息可能存在的失败重试计数
            if (ObjectUtil.isNotEmpty(messageId)) {
                redisTemplate.delete(RETRY_KEY_PREFIX + messageId);
            }
        } catch (Exception e) {
            logger.error("processMessage occurs error ", e);
            // 毒消息防护：达到重试上限仍失败则 ack 丢弃，避免同一条坏消息被 Broker 无限重投、阻塞消费链路
            handleMessageFailure(message, messageId);
        }
    }

    /**
     * 毒消息最大重试次数：超过此次数仍处理失败，判定为不可恢复的坏消息并丢弃
     */
    private static final int MAX_REDELIVERY = 5;

    /**
     * 消息失败重试计数 Redis key 前缀，完整 key：amqp:msg-retry:{messageId}
     */
    private static final String RETRY_KEY_PREFIX = "amqp:msg-retry:";

    /**
     * 处理消息失败：累计重试次数，未达上限则不确认（等待 Broker 重投）；
     * 达到 {@link #MAX_REDELIVERY} 仍失败则强制 ack 丢弃并告警，防止毒消息无限循环。
     *
     * @param message   JMS 消息
     * @param messageId 消息ID（可能为空）
     */
    private void handleMessageFailure(Message message, String messageId) {
        int deliveryCount = nextDeliveryCount(message, messageId);
        if (deliveryCount < MAX_REDELIVERY) {
            // 仍在重试窗口内：不 ack，等待 Broker 重投
            logger.warn("消息处理失败，第{}次投递，等待重试, messageId={}", deliveryCount, messageId);
            return;
        }
        logger.error("消息连续处理失败已达{}次，判定为毒消息，ack 丢弃, messageId={}", MAX_REDELIVERY, messageId);
        try {
            message.acknowledge();
        } catch (JMSException ackEx) {
            logger.error("毒消息 ack 丢弃失败, messageId={}", messageId, ackEx);
        }
        if (ObjectUtil.isNotEmpty(messageId)) {
            redisTemplate.delete(RETRY_KEY_PREFIX + messageId);
        }
    }

    /**
     * 计算并持久化下一次投递计数。优先按 messageId 用 Redis 计数（跨连接/重连稳定，TTL 1 天）；
     * messageId 缺失时退回 JMS 标准的 JMSXDeliveryCount。
     *
     * @param message   JMS 消息
     * @param messageId 消息ID
     * @return 当前是第几次投递（从 1 开始）
     */
    private int nextDeliveryCount(Message message, String messageId) {
        if (ObjectUtil.isNotEmpty(messageId)) {
            String key = RETRY_KEY_PREFIX + messageId;
            String val = redisTemplate.opsForValue().get(key);
            int count = 1;
            if (val != null) {
                try {
                    count = Integer.parseInt(val) + 1;
                } catch (NumberFormatException parseEx) {
                    count = 1;
                }
            }
            redisTemplate.opsForValue().set(key, count + "", 1, TimeUnit.DAYS);
            return count;
        }
        // messageId 缺失：退回 JMS 标准投递计数
        try {
            return Math.max(1, message.getIntProperty("JMSXDeliveryCount"));
        } catch (Exception ex) {
            return 1;
        }
    }


    /**
     * 告警过滤
     * @param key     物模型key  比如 心率：HeartRate
     * @param value   物模型数据是一个Item对象（value,time）
     * @param content 接收到的所有数据
     * @return
     */
    private Integer alertFilter(String key, Content.Item value, Content content) {

        //线程安全的原子类，数据状态 (0:正常  1:异常  2:待处理  3:已处理）
        AtomicReference<Integer> finalStatus = new AtomicReference<>(0);

        //查询产品下所有的设备报警规则
        List<AlertRule> alertRules = alertRuleMapper.selectByFunctionId(key, content.getIotId(), content.getProductKey());
        List<AlertRule> allDeviceAlertRules = alertRuleMapper.selectByFunctionId(key, "-1", content.getProductKey());
        alertRules.addAll(allDeviceAlertRules);

        //如果告警规则数据为空，不需要过滤数据，所有数据正常，状态为0
        if (CollUtil.isEmpty(alertRules)) {
            return finalStatus.get();
        }

        //遍历告警规则，检索当前数据是否符合告警规则
        alertRules.forEach(alertRule -> {

            //临时状态  0 正常   1 异常   2 待处理
            Integer status = 0;

            //报警生效时段
            // 修改点：生效时段未配置或格式非法时原代码会 NPE / 数组越界，改为跳过该规则并告警
            String alertEffectivePeriod = alertRule.getAlertEffectivePeriod();
            if (ObjectUtil.isEmpty(alertEffectivePeriod) || !alertEffectivePeriod.contains("~")) {
                logger.warn("告警规则生效时段配置非法，已跳过, ruleId={}, period={}", alertRule.getId(), alertEffectivePeriod);
                return;
            }
            String[] aepArr = alertEffectivePeriod.split("~");
            if (aepArr.length < 2) {
                logger.warn("告警规则生效时段配置非法，已跳过, ruleId={}, period={}", alertRule.getId(), alertEffectivePeriod);
                return;
            }

            //上报时间
            LocalDateTime time = LocalDateTimeUtil.of(value.getTime());

            //报警生效时段-开始时间
            LocalDateTime startTime = LocalDateTime.of(time.toLocalDate(), LocalTime.parse(aepArr[0], DateTimeFormatter.ISO_LOCAL_TIME));

            //报警生效时段-结束时间
            LocalDateTime endTime = LocalDateTime.of(time.toLocalDate(), LocalTime.parse(aepArr[1], DateTimeFormatter.ISO_LOCAL_TIME));

            //如果上报数据不在生效时段，则停止检查
            if (startTime.isAfter(time) || endTime.isBefore(time)) {
                return;
            }

            //报警规则阈值 与 上报数据进行比对
            //返回值为-1， 表示左边的数比右边的数小, 阈值 < 上报的数据
            int val = alertRule.getValue().compareTo((float) value.getValue());

            //如果告警规则的操作符为 小于 && 阈值 > 上报的数据
            if (alertRule.getOperator().equals(GREATER_THAN_OR_EQUAL) && val < 0) {
                status = 1;
                if (finalStatus.get() != 2) {
                    finalStatus.set(1);
                }
            }

            //如果告警规则的操作符为 小于 && 阈值 < 上报的数据
            if (alertRule.getOperator().equals(LESS_THAN) && val > 0) {
                status = 1;
                if (finalStatus.get() != 2) {
                    finalStatus.set(1);
                }
            }
            //如果没有触发阈值，则中断匹配
            if (status == 0) {
                return;
            }

            //设备ID
            String deviceId = content.getIotId();

            //沉默周期缓存Key
            String slientCacheKey = alertRule.getId() + "_" + deviceId + "_" + key + "_silent";

            //沉默周期的数据
            String silent = redisTemplate.opsForValue().get(slientCacheKey);

            // 沉默周期内 直接跳过
            if (ObjectUtil.isNotEmpty(silent)) {
                return;
            }

            //数据采样时间缓存key
            String aggTimeKey = "aggregation_" + alertRule.getId() + "_" + deviceId + "_" + key;

            //数据采样次数缓存key
            String aggCountkey = alertRule.getId() + "_" + deviceId + "_" + key + "_aggregation";

            //获取采样数据
            //采样时间
            String aggTimeData = redisTemplate.boundValueOps(aggTimeKey).get();
            //采样次数
            String aggCountData = redisTemplate.boundValueOps(aggCountkey).get();

            //判断采样数据是否为空
            if (ObjectUtil.isEmpty(aggTimeData) || ObjectUtil.isEmpty(aggCountData)) {
                //持续周期为1
                if (alertRule.getDuration().equals(1)) {

                    // 异常并满足告警条件 则删除采样时间 采样次数
                    redisTemplate.delete(aggTimeKey);
                    redisTemplate.delete(aggCountkey);

                    // 转化为告警沉默周期
                    // 修改点：原写法 Optional.of(remark).orElse("5") 在 remark 为 null 时会直接抛 NPE，
                    // orElse 分支永远不可达；且 remark 非数字会抛 NumberFormatException。统一走安全解析。
                    redisTemplate.opsForValue().set(slientCacheKey, value.getValue() + "",
                            parseSilentMinutes(alertRule.getRemark(), alertRule.getId()), TimeUnit.MINUTES);
                    finalStatus.set(2);
                    return;
                }

                // 第一次异常 不满足告警条件持续周期次数 则新增采样时间
                redisTemplate.opsForValue().set(aggCountkey, 1 + "", alertRule.getDataAggregationPeriod() * alertRule.getDuration(), TimeUnit.MINUTES);
                redisTemplate.opsForValue().set(aggTimeKey, value.getTime() + "");
                return;
            }

            // 不满足聚合周期,不处理数据
            if (LocalDateTimeUtil.of(Long.parseLong(aggTimeData)).plusMinutes(alertRule.getDataAggregationPeriod()).isAfter(LocalDateTimeUtil.of(value.getTime()))) {
                return;
            }

            // 满足采样时间,假如数据是正常的，则删除临时存储的数据
            if (status == 0) {
                // 正常 则删除采样时间 采样次数
                redisTemplate.delete(aggTimeKey);
                redisTemplate.delete(aggCountkey);
                return;
            }

            // 新增异常次数
            int count = Integer.parseInt(aggCountData) + 1;
            redisTemplate.opsForValue().set(aggCountkey, count + "", alertRule.getDataAggregationPeriod() * alertRule.getDuration(), TimeUnit.MINUTES);

            // 异常次数是否满足持续周期
            // 修改点：① getDuration() 为 null 时拆箱会 NPE，中断告警链；先判空给默认 1 次。
            // ② 原用 count != duration 精确相等判断，若因并发/重启跳过恰好等于 duration 的那一次，
            //    告警将永远不触发；改为 count < duration（持续中）才返回，达到阈值即告警。
            Integer duration = alertRule.getDuration();
            if (duration == null) {
                duration = 1;
            }
            if (count < duration) {
                // 异常 但不满足告警条件持续周期次数 则新增采样时间
                redisTemplate.opsForValue().set(aggTimeKey, value.getTime() + "");
                return;
            }

            // 满足持续周期
            // 异常并满足告警条件 则删除采样时间 采样次数
            redisTemplate.delete(aggTimeKey);
            redisTemplate.delete(aggCountkey);

            // 转化为告警沉默周期
            // 修改点：remark 为空或非数字时原代码抛异常中断整条规则链，改为安全解析并回退默认值
            redisTemplate.opsForValue().set(slientCacheKey, value.getValue() + "",
                    parseSilentMinutes(alertRule.getRemark(), alertRule.getId()), TimeUnit.MINUTES);
            //数据设置为待处理状态
            finalStatus.set(2);
        });
        return finalStatus.get();
    }

    /**
     * 解析告警沉默周期（分钟），配置为空或非法时回退默认值
     *
     * @param remark 告警规则备注字段，存放沉默周期分钟数
     * @param ruleId 告警规则ID，仅用于日志定位
     * @return 沉默周期分钟数，非法时返回默认 5 分钟
     */
    private int parseSilentMinutes(String remark, Long ruleId) {
        if (ObjectUtil.isEmpty(remark)) {
            return DEFAULT_SILENT_MINUTES;
        }
        try {
            int minutes = Integer.parseInt(remark.trim());
            return minutes > 0 ? minutes : DEFAULT_SILENT_MINUTES;
        } catch (NumberFormatException e) {
            logger.warn("告警沉默周期配置非法，回退默认{}分钟, ruleId={}, remark={}", DEFAULT_SILENT_MINUTES, ruleId, remark);
            return DEFAULT_SILENT_MINUTES;
        }
    }

    private JmsConnectionListener myJmsConnectionListener = new JmsConnectionListener() {
        /**
         * 连接成功建立。
         */
        @Override
        public void onConnectionEstablished(URI remoteURI) {
            logger.info("onConnectionEstablished, remoteUri:{}", remoteURI);
        }

        /**
         * 尝试过最大重试次数之后，最终连接失败。
         */
        @Override
        public void onConnectionFailure(Throwable error) {
            logger.error("onConnectionFailure, {}", error.getMessage());
        }

        /**
         * 连接中断。
         */
        @Override
        public void onConnectionInterrupted(URI remoteURI) {
            logger.info("onConnectionInterrupted, remoteUri:{}", remoteURI);
        }

        /**
         * 连接中断后又自动重连上。
         */
        @Override
        public void onConnectionRestored(URI remoteURI) {
            logger.info("onConnectionRestored, remoteUri:{}", remoteURI);
        }

        @Override
        public void onInboundMessage(JmsInboundMessageDispatch envelope) {
        }

        @Override
        public void onSessionClosed(Session session, Throwable cause) {
        }

        @Override
        public void onConsumerClosed(MessageConsumer consumer, Throwable cause) {
        }

        @Override
        public void onProducerClosed(MessageProducer producer, Throwable cause) {
        }
    };

    /**
     * 计算签名，password组装方法，请参见AMQP客户端接入说明文档。
     */
    private static String doSign(String toSignString, String secret, String signMethod) throws Exception {
        SecretKeySpec signingKey = new SecretKeySpec(secret.getBytes(), signMethod);
        Mac mac = Mac.getInstance(signMethod);
        mac.init(signingKey);
        byte[] rawHmac = mac.doFinal(toSignString.getBytes());
        return Base64.encodeBase64String(rawHmac);
    }

    @Override
    public void run(ApplicationArguments args) {
        // 修改点：捕获启动异常，避免消息中间件（阿里云 IoT AMQP）暂不可用时导致整个应用上下文启动失败
        try {
            start();
        } catch (Exception e) {
            logger.error("AMQP 客户端启动失败，IoT 设备数据接收已停用", e);
        }
    }

    /**
     * 容器销毁时统一关闭所有 AMQP 连接，避免连接泄漏
     */
    @PreDestroy
    public void destroy() {
        for (Connection connection : connections) {
            try {
                connection.close();
            } catch (JMSException e) {
                logger.error("关闭 AMQP 连接失败", e);
            }
        }
        connections.clear();
    }
}
