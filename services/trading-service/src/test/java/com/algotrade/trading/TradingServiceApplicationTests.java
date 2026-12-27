package com.algotrade.trading;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.algotrade.trading.service.KiteClientProvider;
import com.algotrade.trading.service.KotakApiService;

@SpringBootTest(properties = "app.monitor.reconcile-interval-ms=3600000")
class TradingServiceApplicationTests {

	@MockitoBean
	private KiteClientProvider kiteClientProvider;

	@MockitoBean
	private KotakApiService kotakApiService;

	@Test
	void contextLoads() {
	}

}
