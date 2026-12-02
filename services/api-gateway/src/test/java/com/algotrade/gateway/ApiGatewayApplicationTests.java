package com.algotrade.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.boot.test.context.SpringBootTest;

import reactor.core.publisher.Mono;

@SpringBootTest
class ApiGatewayApplicationTests {

	@Autowired
	private RouteLocator routeLocator;

	@Test
	void contextLoads() {
	}

	@Test
	void publicAuthEndpointsUsePublicRouteWithoutJwtFilter() {
		Route route = matchingRoute("/api/auth/register");
		Route protectedRoute = matchingRoute("/api/auth/me");

		assertEquals("auth-service-public", route.getId());
		assertTrue(route.getFilters().size() < protectedRoute.getFilters().size());
	}

	@Test
	void protectedAuthEndpointUsesJwtFilter() {
		Route route = matchingRoute("/api/auth/me");

		assertEquals("auth-service-protected", route.getId());
		assertFalse(route.getFilters().isEmpty());
	}

	@Test
	void marketEndpointUsesMarketRouteAndJwtFilter() {
		Route route = matchingRoute("/api/market/quotes");

		assertEquals("market-service", route.getId());
		assertFalse(route.getFilters().isEmpty());
	}

	@Test
	void algorithmicTradingRouteTakesPriorityOverStandardTradingRoute() {
		Route route = matchingRoute("/api/trading/algo/run");

		assertEquals("trading-algo-execution", route.getId());
		assertFalse(route.getFilters().isEmpty());
	}

	@Test
	void standardTradingEndpointUsesStandardTradingRoute() {
		Route route = matchingRoute("/api/trading/orders");

		assertEquals("trading-service", route.getId());
		assertFalse(route.getFilters().isEmpty());
	}

	private Route matchingRoute(String path) {
		List<Route> routes = routeLocator.getRoutes().collectList().block();
		assertNotNull(routes);
		var exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path).build());

		for (Route route : routes) {
			if (Boolean.TRUE.equals(Mono.from(route.getPredicate().apply(exchange)).block())) {
				return route;
			}
		}
		throw new AssertionError("No route matched " + path);
	}
}
