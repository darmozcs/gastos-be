package com.darmoz.gastos.sync;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sync")
public class SyncController {

	private final MailSyncService sync;

	public SyncController(MailSyncService sync) {
		this.sync = sync;
	}

	@PostMapping
	public MailSyncService.SyncResult syncNow() {
		return sync.sync();
	}

	@PostMapping("/backfill")
	public MailSyncService.SyncResult backfill(
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate since) {
		return sync.backfill(since);
	}
}
