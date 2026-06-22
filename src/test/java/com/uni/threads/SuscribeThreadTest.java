package com.uni.threads;

import com.uni.utils.http.LAPIHttpConnection;
import com.xsy.yushi.lapi.config.YuShiLapiConfig;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Queue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuscribeThreadTest {

	@Test
	void shouldCancelExistingSubscriptionAndSubscribeAgainWhenNoDataTimesOut() {
		YuShiLapiConfig config = reconnectConfig();
		config.markDataReceived(1_000L);
		TestSuscribeThread thread = new TestSuscribeThread(config, 7);
		thread.subscribeId = 5;

		boolean reconnected = thread.reconnectForNoDataIfNecessary(301_000L);

		assertTrue(reconnected);
		assertEquals(1, thread.cancelCalls);
		assertEquals(5, thread.cancelledSubscribeId);
		assertEquals(1, thread.connectionRebuilds);
		assertEquals(1, thread.subscribeCalls);
		assertEquals(7, thread.getSubscribeId());
		assertFalse(config.shouldReconnectForNoData(301_001L));
	}

	@Test
	void shouldStayRunningAndRetryAfterCooldownWhenReconnectSubscribeFails() {
		YuShiLapiConfig config = reconnectConfig();
		config.markDataReceived(1_000L);
		TestSuscribeThread thread = new TestSuscribeThread(config, -1, 9);
		thread.subscribeId = 5;

		boolean firstReconnect = thread.reconnectForNoDataIfNecessary(301_000L);
		boolean cooldownReconnect = thread.reconnectForNoDataIfNecessary(360_999L);
		boolean secondReconnect = thread.reconnectForNoDataIfNecessary(361_000L);

		assertFalse(firstReconnect);
		assertFalse(thread.isStop());
		assertFalse(cooldownReconnect);
		assertTrue(secondReconnect);
		assertEquals(2, thread.subscribeCalls);
		assertEquals(1, thread.cancelCalls);
		assertEquals(2, thread.connectionRebuilds);
		assertEquals(9, thread.getSubscribeId());
	}

	private YuShiLapiConfig reconnectConfig() {
		YuShiLapiConfig config = new YuShiLapiConfig();
		config.setUsername("admin");
		config.setPassword("password");
		config.setIp("192.168.1.10");
		config.setNoDataReconnectSeconds(300);
		config.setNoDataReconnectCooldownSeconds(60);
		return config;
	}

	private static class TestSuscribeThread extends SuscribeThread {
		private final Queue<Integer> subscribeResults = new ArrayDeque<>();
		private int subscribeCalls;
		private int cancelCalls;
		private int cancelledSubscribeId;
		private int connectionRebuilds;

		private TestSuscribeThread(YuShiLapiConfig config, int... subscribeResults) {
			super(config);
			for (int subscribeResult : subscribeResults) {
				this.subscribeResults.add(subscribeResult);
			}
		}

		@Override
		public int subscribe() {
			subscribeCalls++;
			return subscribeResults.remove();
		}

		@Override
		protected boolean cancelSubscription(int subscribeId) {
			cancelCalls++;
			cancelledSubscribeId = subscribeId;
			return true;
		}

		@Override
		protected LAPIHttpConnection createHttpConnection() {
			connectionRebuilds++;
			return null;
		}
	}
}
