package com.lachozag4.pisip.infraestructura.repositorios;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lachozag4.pisip.infraestructura.persistencia.jpa.PagoItemJpa;

public interface IPagoItemJpaRepositorio extends JpaRepository<PagoItemJpa, Integer> {

	List<PagoItemJpa> findByFkPago_Idpago(int idpago);

	@Query("SELECT COALESCE(SUM(i.cantidad), 0) FROM PagoItemJpa i WHERE i.fkDetalle = :iddetalle AND i.fkPago.anulado = false")
	Long cantidadPagadaDetalle(@Param("iddetalle") int iddetalle);
}
