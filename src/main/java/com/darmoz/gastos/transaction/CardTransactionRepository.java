package com.darmoz.gastos.transaction;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface CardTransactionRepository
		extends JpaRepository<CardTransaction, Long>, JpaSpecificationExecutor<CardTransaction> {

	@Query("select t.gmailMessageId from CardTransaction t where t.gmailMessageId in :ids")
	Set<String> findExistingMessageIds(Collection<String> ids);

	boolean existsByGmailMessageId(String gmailMessageId);

	interface CardView {
		String getCardBrand();
		String getCardLast4();
	}

	@Query("select distinct t.cardBrand as cardBrand, t.cardLast4 as cardLast4 from CardTransaction t order by t.cardBrand, t.cardLast4")
	List<CardView> findCards();
}
