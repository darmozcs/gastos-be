package com.darmoz.gastos.template;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "gas_email_template")
public class EmailTemplate {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String name;

	@Column(name = "from_filter", nullable = false)
	private String fromFilter;

	@Column(name = "subject_filter")
	private String subjectFilter;

	@Column(name = "body_regex", nullable = false, columnDefinition = "text")
	private String bodyRegex;

	@Column(name = "date_format", nullable = false)
	private String dateFormat;

	@Column(name = "decimal_separator", nullable = false, length = 1)
	private String decimalSeparator = ",";

	@Column(nullable = false)
	private String timezone = "America/Montevideo";

	@Column(nullable = false)
	private boolean enabled = true;

	@Column(name = "created_at", nullable = false, insertable = false, updatable = false)
	private Instant createdAt;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getFromFilter() { return fromFilter; }
	public void setFromFilter(String fromFilter) { this.fromFilter = fromFilter; }
	public String getSubjectFilter() { return subjectFilter; }
	public void setSubjectFilter(String subjectFilter) { this.subjectFilter = subjectFilter; }
	public String getBodyRegex() { return bodyRegex; }
	public void setBodyRegex(String bodyRegex) { this.bodyRegex = bodyRegex; }
	public String getDateFormat() { return dateFormat; }
	public void setDateFormat(String dateFormat) { this.dateFormat = dateFormat; }
	public String getDecimalSeparator() { return decimalSeparator; }
	public void setDecimalSeparator(String decimalSeparator) { this.decimalSeparator = decimalSeparator; }
	public String getTimezone() { return timezone; }
	public void setTimezone(String timezone) { this.timezone = timezone; }
	public boolean isEnabled() { return enabled; }
	public void setEnabled(boolean enabled) { this.enabled = enabled; }
	public Instant getCreatedAt() { return createdAt; }

	/** Consulta de Gmail que trae los candidatos de este template. */
	public String gmailQuery() {
		var q = new StringBuilder("from:").append(fromFilter);
		if (subjectFilter != null && !subjectFilter.isBlank()) {
			q.append(" subject:\"").append(subjectFilter.replace("\"", "")).append('"');
		}
		return q.toString();
	}
}
