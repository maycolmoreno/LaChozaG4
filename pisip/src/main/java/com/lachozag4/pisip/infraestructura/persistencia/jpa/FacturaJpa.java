package com.lachozag4.pisip.infraestructura.persistencia.jpa;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "factura")
@Getter
@Setter
@NoArgsConstructor
public class FacturaJpa {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private int idfactura;

	@Column(nullable = false)
	private int idcuenta;

	@Column(nullable = false, length = 3)
	private String establecimiento;

	@Column(name = "punto_emision", nullable = false, length = 3)
	private String puntoEmision;

	@Column(nullable = false)
	private int secuencial;

	@Column(name = "clave_acceso", nullable = false, unique = true, length = 49)
	private String claveAcceso;

	@Column(nullable = false)
	private short ambiente;

	@Column(nullable = false, length = 20)
	private String estado;

	@Column(name = "fecha_emision", nullable = false)
	private LocalDateTime fechaEmision;

	@Column(name = "tipo_identificacion", nullable = false, length = 2)
	private String tipoIdentificacion;

	@Column(nullable = false, length = 20)
	private String identificacion;

	@Column(name = "razon_social", nullable = false, length = 300)
	private String razonSocial;

	@Column(length = 150)
	private String email;

	@Column(length = 300)
	private String direccion;

	@Column(nullable = false)
	private double subtotal;

	@Column(nullable = false)
	private double iva;

	@Column(nullable = false)
	private double total;

	@Column(columnDefinition = "TEXT")
	private String xml;

	@Column(name = "numero_autorizacion", length = 49)
	private String numeroAutorizacion;

	@Column(name = "fecha_autorizacion")
	private LocalDateTime fechaAutorizacion;

	@Column(columnDefinition = "TEXT")
	private String mensajes;

	@Column(length = 100)
	private String usuario;

	@Column(name = "correo_enviado")
	private LocalDateTime correoEnviado;

	@Column(name = "correo_error", columnDefinition = "TEXT")
	private String correoError;
}
