package com.lachozag4.pisip.infraestructura.persistencia.jpa;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "configuracion_correo")
@Getter
@Setter
@NoArgsConstructor
public class ConfiguracionCorreoJpa {

	@Id
	private int id = 1;

	@Column(nullable = false, length = 200)
	private String host;

	@Column(nullable = false)
	private int puerto;

	@Column(length = 200)
	private String usuario;

	@Column(name = "clave_cifrada", columnDefinition = "TEXT")
	private String claveCifrada;

	@Column(nullable = false, length = 200)
	private String remitente;

	@Column(name = "actualizado_por", length = 100)
	private String actualizadoPor;

	@Column(nullable = false)
	private LocalDateTime fecha;
}
