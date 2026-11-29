package com.lachozag4.pisip.infraestructura.persistencia.jpa;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "pago_item")
@Getter
@Setter
@NoArgsConstructor
public class PagoItemJpa implements Serializable {

	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private int idpagoitem;

	@ManyToOne
	@JoinColumn(name = "fk_pago", nullable = false)
	private PagoJpa fkPago;

	/** Linea de pedido que se paga; NULL si la linea ya se elimino (el pago se conserva). */
	@Column(name = "fk_detalle")
	private Integer fkDetalle;

	@Column(nullable = false, length = 200)
	private String producto;

	@Column(nullable = false)
	private int cantidad;

	@Column(name = "precio_unitario", nullable = false)
	private double precioUnitario;
}
