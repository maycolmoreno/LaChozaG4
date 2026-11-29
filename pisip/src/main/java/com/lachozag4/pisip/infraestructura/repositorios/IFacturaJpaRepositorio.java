package com.lachozag4.pisip.infraestructura.repositorios;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.lachozag4.pisip.infraestructura.persistencia.jpa.FacturaJpa;

public interface IFacturaJpaRepositorio extends JpaRepository<FacturaJpa, Integer> {

	List<FacturaJpa> findByIdcuentaOrderByIdfacturaDesc(int idcuenta);

	List<FacturaJpa> findByFechaEmisionBetweenOrderByIdfacturaDesc(LocalDateTime desde, LocalDateTime hasta);

	/** Incrementa y devuelve el secuencial en una sola sentencia: dos cajeros nunca obtienen el mismo numero. */
	@Transactional
	@Query(value = "INSERT INTO secuencial_factura (tipo, ambiente, establecimiento, punto_emision, ultimo) "
			+ "VALUES (:tipo, :ambiente, :establecimiento, :puntoEmision, 1) "
			+ "ON CONFLICT (tipo, ambiente, establecimiento, punto_emision) "
			+ "DO UPDATE SET ultimo = secuencial_factura.ultimo + 1 RETURNING ultimo", nativeQuery = true)
	Integer siguienteSecuencial(@Param("tipo") String tipo, @Param("ambiente") int ambiente,
			@Param("establecimiento") String establecimiento, @Param("puntoEmision") String puntoEmision);
}
