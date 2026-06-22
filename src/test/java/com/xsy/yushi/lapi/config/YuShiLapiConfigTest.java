package com.xsy.yushi.lapi.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YuShiLapiConfigTest {

	@Test
	void shouldNotReconnectBeforeNoDataThreshold() {
		YuShiLapiConfig config = new YuShiLapiConfig();
		config.setNoDataReconnectSeconds(300);
		config.markDataReceived(1_000L);

		assertFalse(config.shouldReconnectForNoData(300_999L));
	}

	@Test
	void shouldReconnectAfterNoDataThreshold() {
		YuShiLapiConfig config = new YuShiLapiConfig();
		config.setNoDataReconnectSeconds(300);
		config.markDataReceived(1_000L);

		assertTrue(config.shouldReconnectForNoData(301_000L));
	}

	@Test
	void shouldResetNoDataTimerWhenDataArrives() {
		YuShiLapiConfig config = new YuShiLapiConfig();
		config.setNoDataReconnectSeconds(300);
		config.markDataReceived(1_000L);
		assertTrue(config.shouldReconnectForNoData(301_000L));

		config.markDataReceived(301_000L);

		assertFalse(config.shouldReconnectForNoData(301_001L));
	}

	@Test
	void shouldNotReconnectAgainDuringCooldown() {
		YuShiLapiConfig config = new YuShiLapiConfig();
		config.setNoDataReconnectSeconds(300);
		config.setNoDataReconnectCooldownSeconds(60);
		config.markDataReceived(1_000L);

		config.markReconnectAttempt(301_000L);

		assertFalse(config.shouldReconnectForNoData(360_999L));
		assertTrue(config.shouldReconnectForNoData(361_000L));
	}

	@Test
	void shouldNotReconnectWhenDisabled() {
		YuShiLapiConfig config = new YuShiLapiConfig();
		config.setNoDataReconnectEnabled(false);
		config.setNoDataReconnectSeconds(300);
		config.markDataReceived(1_000L);

		assertFalse(config.shouldReconnectForNoData(301_000L));
	}
}
