package com.lachozag4.pisip.infraestructura.persistencia.jpa;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "firma_electronica")
@Getter
@Setter
@NoArgsConstructor
public class FirmaElectronicaJpa {

	@Id
	private int id = 1;

	@Column(nullable = false)
	private byte[] archivo;

	@Column(name = "clave_cifrada", nullable = false, columnDefinition = "TEXT")
	private String claveCifrada;

	@Column(nullable = false, length = 300)
	private String titular;

	@Column(name = "valido_desde", nullable = false)
	private LocalDate validoDesde;

	@Column(name = "valido_hasta", nullable = false)
	private LocalDate validoHasta;

	@Column(name = "subida_por", length = 100)
	private String subidaPor;

	@Column(nullable = false)
	private LocalDateTime fecha;
}
