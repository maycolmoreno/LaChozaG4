package com.lachozag4.pisip.infraestructura.persistencia.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "negocio")
@Getter
@Setter
@NoArgsConstructor
public class NegocioJpa {

	@Id
	private int idnegocio = 1;

	@Column(nullable = false, length = 100)
	private String nombre;

	@Column(nullable = false, length = 60)
	private String tipo;

	@Column(name = "logo_url", length = 300)
	private String logoUrl;

	@Column(name = "simbolo_moneda", nullable = false, length = 5)
	private String simboloMoneda;

	@Column(name = "pie_comprobante", length = 200)
	private String pieComprobante;

	@Column(length = 13)
	private String ruc;

	@Column(name = "razon_social", length = 200)
	private String razonSocial;

	@Column(name = "direccion_matriz", length = 300)
	private String direccionMatriz;

	@Column(nullable = false, length = 3)
	private String establecimiento = "001";

	@Column(name = "punto_emision", nullable = false, length = 3)
	private String puntoEmision = "001";

	@Column(name = "leyenda_regimen", nullable = false, length = 100)
	private String leyendaRegimen = "Contribuyente Régimen RIMPE";

	@Column(nullable = false)
	private short ambiente = 1;
}
