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
}
