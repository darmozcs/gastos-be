package com.darmoz.gastos.config;

import java.time.Duration;
import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("gastos")
public record GastosProperties(String timezone, String uiUrl, String tokenKey, Google google, Sync sync) {

	public record Google(String clientId, String clientSecret, String redirectUri) {

		public boolean configured() {
			return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
		}
	}

	public record Sync(boolean enabled, Duration interval, int initialDays) {
	}

	public ZoneId zone() {
		return ZoneId.of(timezone);
	}
}
