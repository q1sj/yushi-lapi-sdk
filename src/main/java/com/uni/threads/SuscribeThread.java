package com.uni.threads;

import com.uni.beans.DataInfo;
import com.uni.beans.Response.LAPIResponse;
import com.uni.utils.http.HttpResult;
import com.uni.utils.http.LAPIHttpConnection;
import com.xsy.yushi.lapi.config.YuShiLapiConfig;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class SuscribeThread extends Thread {
	private volatile boolean isStop = false;
	private final YuShiLapiConfig config;
	private LAPIHttpConnection http;
	@Getter
	protected volatile int subscribeId = 0;

	public SuscribeThread(YuShiLapiConfig config) {
		super("yushi-lapi-sub-" + config.getIp());
		setDaemon(true);
		this.config = config;
		this.http = new LAPIHttpConnection(config.getUsername(), config.getPassword());
	}

	@Override
	public void run() {
		if (subscribeId == 0) {
			this.subscribeId = subscribe();
		}

		if (this.subscribeId == -1) {
			log.info("subscribe failed");
			return;
		}

		int keepaliveTime = 0;
		int keepaliveCount = 0;

		while (!isStop) {
			try {
				Thread.sleep(1000);
				if (isStop) {
					return;
				}

				if (reconnectForNoDataIfNecessary(System.currentTimeMillis())) {
					keepaliveTime = 0;
					continue;
				}

				keepaliveTime++;
				if (subscribeId > 0 && keepaliveTime >= config.SubscriptionDuration - 10) {
					boolean res = refreshSubscription(this.subscribeId, config.SubscriptionDuration);
					keepaliveCount++;
					log.info("刷新保活次数：{}", keepaliveCount);
					if (res) {
						keepaliveTime = 0;
					}
				}
			} catch (Exception e) {
				log.error(e.getMessage(), e);
			}
		}
	}

	/**
	 * 进行事件订阅
	 */
	public int subscribe() {
		// 填充“事件订阅”的requestBody请求体
		String requestBody = "{" +
				"\"AddressType\": " + config.receiveAlarmDataAddressType + "," +
				"\"IPAddress\": \"" + config.receiveAlarmDataAddress + "\"," +
				"\"Port\": " + config.receiveAlarmDataPort + "," +
				"\"Duration\": " + config.SubscriptionDuration + "," +
				"\"SubscribeEvent\": {" +
				"\"Num\":" + config.SubscriptionObjNum + "," +
				"\"SubScribeObjList\": [{" +
				"\"EventType\": \"" + config.SubscriptionEventType + "\"," +
				"\"PictureType\":" + config.SubscriptionPictureType +
				"}]}}";

		log.info("订阅参数：{}", requestBody);
		// 发送http POST 请求
		HttpResult httpResult = this.http.post(config.getSubscribeURL(), requestBody);
		LAPIResponse lapiResponse = httpResult.readLAPIResponse(DataInfo.class);
		String alarmReturnData = "Method:POST" + "\n" + "URL:" + config.getSubscribeURL() + "\n" + "Response:" + httpResult.readResponseString();
		log.info(alarmReturnData);
		if (lapiResponse.getResponseCode() != 0) {
			log.info("订阅失败");
			return -1;
		}
		// 提取返回数据Response的Data下的ID值
		DataInfo dataInfo = lapiResponse.getData();
		int subscribeId = dataInfo.getId();
		log.info("订阅成功，订阅id号：{}", subscribeId);
		this.subscribeId = subscribeId;
		config.setSubscribeId(subscribeId);
		config.markDataReceived();
		return subscribeId;
	}

	/**
	 * 刷新订阅
	 */
	private boolean refreshSubscription(int subscribeId, int duration) {
		log.info("正在刷新保活，订阅ID号：{}", subscribeId);
		// 填充“刷新订阅”的requestBody请求体
		String requestBody = "{\"Duration\": " + duration + "}";
		// 发送http PUT 请求
		HttpResult httpResult = http.put(config.getSubscribeURL() + "/" + subscribeId, requestBody);
		// 提取返回数据Response下的StatusCode状态码
		LAPIResponse lapiResponse = httpResult.readLAPIResponse();
		String alarmReturnData = "Method:PUT" + "\n" + "URL:" + config.getSubscribeURL() + "/" + subscribeId + "\n" + "Response:" + httpResult.readResponseString();
		log.info(alarmReturnData);
		int statusCode = lapiResponse.getResponseCode();

		if (statusCode == 0) {
			log.info("刷新保活成功");
			return true;
		} else {
			log.info("刷新保活失败");
			return false;
		}
	}

	protected boolean cancelSubscription(int subscribeId) {
		log.info("cancelling subscription, subscribeId:{}", subscribeId);
		HttpResult httpResult = http.delete(config.getSubscribeURL() + "/" + subscribeId);
		LAPIResponse lapiResponse = httpResult.readLAPIResponse();
		String alarmReturnData = "Method:DELETE" + "\n" + "URL:" + config.getSubscribeURL() + "/" + subscribeId + "\n" + "Response:" + httpResult.readResponseString();
		log.info(alarmReturnData);
		int statusCode = lapiResponse.getResponseCode();

		if (statusCode == 0) {
			log.info("cancel subscription success");
			return true;
		} else {
			log.info("cancel subscription failed");
			return false;
		}
	}

	boolean reconnectForNoDataIfNecessary(long nowMillis) {
		if (!config.shouldReconnectForNoData(nowMillis)) {
			return false;
		}
		config.markReconnectAttempt(nowMillis);
		log.warn("no data received for {} seconds, reconnecting device {}", config.getNoDataReconnectSeconds(), config.getIp());

		if (subscribeId > 0) {
			try {
				cancelSubscription(subscribeId);
			} catch (Exception e) {
				log.error("cancel subscription before reconnect failed: {}", e.getMessage(), e);
			}
		}

		this.http = createHttpConnection();
		int newSubscribeId = subscribe();
		this.subscribeId = newSubscribeId;
		if (newSubscribeId > 0) {
			config.setSubscribeId(newSubscribeId);
			config.markDataReceived(nowMillis);
			log.info("reconnect device success, subscribeId:{}", newSubscribeId);
			return true;
		}
		log.error("reconnect device failed {}", config.getIp());
		return false;
	}

	protected LAPIHttpConnection createHttpConnection() {
		return new LAPIHttpConnection(config.getUsername(), config.getPassword());
	}

	public void stopRefreshAndCancelSubscription() {
		this.isStop = true;
		if (this.subscribeId > 0) {
			cancelSubscription(this.subscribeId);
		}
	}

	public boolean isStop() {
		return isStop;
	}
}
