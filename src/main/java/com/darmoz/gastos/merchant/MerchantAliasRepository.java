package com.darmoz.gastos.merchant;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantAliasRepository extends JpaRepository<MerchantAlias, String> {

	/** merchant → alias para los comercios dados (los que no tienen alias no aparecen). */
	default Map<String, String> aliasesFor(Collection<String> merchants) {
		return findAllById(merchants).stream()
				.collect(Collectors.toMap(MerchantAlias::getMerchant, MerchantAlias::getAlias));
	}
}
