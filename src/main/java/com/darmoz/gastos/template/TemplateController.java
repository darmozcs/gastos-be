package com.darmoz.gastos.template;

import java.util.List;
import java.util.NoSuchElementException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Templates de parseo: permiten sumar otros tipos de aviso sin tocar código. */
@RestController
@RequestMapping("/api/templates")
public class TemplateController {

	private final EmailTemplateRepository repository;
	private final TemplateParser parser;

	public TemplateController(EmailTemplateRepository repository, TemplateParser parser) {
		this.repository = repository;
		this.parser = parser;
	}

	public record TemplateRequest(
			@NotBlank String name,
			@NotBlank String fromFilter,
			String subjectFilter,
			@NotBlank String bodyRegex,
			@NotBlank String dateFormat,
			@NotBlank String decimalSeparator,
			@NotBlank String timezone,
			boolean enabled) {
	}

	public record TestRequest(@NotBlank String body) {
	}

	public record TestResponse(boolean matched, String plainText, ParsedTransaction result) {
	}

	@GetMapping
	public List<EmailTemplate> list() {
		return repository.findAllByOrderById();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Transactional
	public EmailTemplate create(@Valid @RequestBody TemplateRequest request) {
		return repository.save(apply(new EmailTemplate(), request));
	}

	@PutMapping("/{id}")
	@Transactional
	public EmailTemplate update(@PathVariable Long id, @Valid @RequestBody TemplateRequest request) {
		return apply(find(id), request);
	}

	/** Prueba un template contra el cuerpo de un mail pegado (HTML o texto). */
	@PostMapping("/{id}/test")
	public TestResponse test(@PathVariable Long id, @Valid @RequestBody TestRequest request) {
		var result = parser.tryParse(find(id), request.body());
		return new TestResponse(result.isPresent(), TemplateParser.toPlainText(request.body()), result.orElse(null));
	}

	private EmailTemplate find(Long id) {
		return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Template " + id + " no existe"));
	}

	private static EmailTemplate apply(EmailTemplate t, TemplateRequest r) {
		TemplateParser.validate(r.bodyRegex(), r.dateFormat(), r.decimalSeparator(), r.timezone());
		t.setName(r.name().trim());
		t.setFromFilter(r.fromFilter().trim());
		t.setSubjectFilter(r.subjectFilter() == null || r.subjectFilter().isBlank() ? null : r.subjectFilter().trim());
		t.setBodyRegex(r.bodyRegex());
		t.setDateFormat(r.dateFormat());
		t.setDecimalSeparator(r.decimalSeparator());
		t.setTimezone(r.timezone());
		t.setEnabled(r.enabled());
		return t;
	}
}
