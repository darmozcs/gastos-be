package com.darmoz.gastos.gmail;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GmailCredentialRepository extends JpaRepository<GmailCredential, Long> {

	/** App de un solo usuario: la credencial vigente es la última conectada. */
	Optional<GmailCredential> findFirstByOrderByConnectedAtDesc();
}
