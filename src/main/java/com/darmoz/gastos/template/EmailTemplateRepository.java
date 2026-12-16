package com.darmoz.gastos.template;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailTemplateRepository extends JpaRepository<EmailTemplate, Long> {

	List<EmailTemplate> findByEnabledTrueOrderById();

	List<EmailTemplate> findAllByOrderById();
}
