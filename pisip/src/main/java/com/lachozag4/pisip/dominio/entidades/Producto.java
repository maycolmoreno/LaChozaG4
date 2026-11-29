package com.lachozag4.pisip.dominio.entidades;

import java.io.Serializable;

public class Producto implements Serializable {

	private static final long serialVersionUID = 1L;
	
	private final int idproducto;
    private final String nombre;
    private final double precio;
    private final int stockActual;
    private final String descripcion;
    private final String imagenUrl;
	private final String thumbnailUrl;
    private final boolean estado;
    private final boolean controlaStock;
    private final double tarifaIva;
	private Categoria fkCategoria;

	
	
	/** Constructor de compatibilidad: el producto controla stock (comportamiento por defecto). */
	public Producto(int idproducto, String nombre, double precio, int stockActual, String descripcion, String imagenUrl,
			String thumbnailUrl, boolean estado, Categoria fkCategoria) {
		this(idproducto, nombre, precio, stockActual, descripcion, imagenUrl, thumbnailUrl, estado, true, fkCategoria);
	}

	/** Constructor de compatibilidad: tarifa general de IVA. */
	public Producto(int idproducto, String nombre, double precio, int stockActual, String descripcion, String imagenUrl,
			String thumbnailUrl, boolean estado, boolean controlaStock, Categoria fkCategoria) {
		this(idproducto, nombre, precio, stockActual, descripcion, imagenUrl, thumbnailUrl, estado, controlaStock,
				com.lachozag4.pisip.dominio.servicios.CalculoIva.TARIFA_GENERAL, fkCategoria);
	}

	@Default
	public Producto(int idproducto, String nombre, double precio, int stockActual, String descripcion, String imagenUrl,
			String thumbnailUrl, boolean estado, boolean controlaStock, double tarifaIva, Categoria fkCategoria) {
		this.tarifaIva = tarifaIva;
		this.idproducto = idproducto;
		this.nombre = nombre;
		this.precio = precio;
		this.stockActual = stockActual;
		this.descripcion = descripcion;
		this.imagenUrl = imagenUrl;
		this.thumbnailUrl = thumbnailUrl;
		this.estado = estado;
		this.controlaStock = controlaStock;
		this.fkCategoria = fkCategoria;
	}

	/** Porcentaje de IVA que ya incluye el precio (15, 5, 0...). */
	public double getTarifaIva() {
		return tarifaIva;
	}

	public int getIdproducto() {
		return idproducto;
	}

	public String getNombre() {
		return nombre;
	}

	public double getPrecio() {
		return precio;
	}

	public int getStockActual() {
		return stockActual;
	}

	public String getDescripcion() {
		return descripcion;
	}

	public String getImagenUrl() {
		return imagenUrl;
	}

	public String getThumbnailUrl() {
		return thumbnailUrl;
	}

	/** false = servicio sin inventario (ej. ingreso a piscina). */
	public boolean isControlaStock() {
		return controlaStock;
	}

	public boolean isEstado() {
		return estado;
	}

	

    /** true si el producto es de la categoria BAR (se prepara en la barra). */
    public boolean esDeBar() {
        return fkCategoria != null && fkCategoria.esBar();
    }

    public boolean estaActivo() {
        return estado;
    }
    

    public Categoria getFkCategoria() {
		return fkCategoria;
	}

	public void setFkCategoria(Categoria fkCategoria) {
		this.fkCategoria = fkCategoria;
	}

	/**
     * Verifica si hay stock suficiente para la cantidad solicitada
     */
    public boolean hayStockDisponible(int cantidadRequerida) {
        if (!controlaStock) {
            return true;
        }
        return stockActual >= cantidadRequerida;
    }

    /**
     * Retorna nueva instancia con stock descontado (inmutabilidad)
     */
    public Producto descontarStock(int cantidad) {
        if (!controlaStock) {
            return this; // un servicio (p. ej. entrada a la piscina) no tiene inventario que descontar
        }
        if (!hayStockDisponible(cantidad)) {
            throw new IllegalArgumentException(
                "Stock insuficiente para " + nombre + ". Disponible: " + stockActual + ", Solicitado: " + cantidad);
        }
        return new Producto(idproducto, nombre, precio, stockActual - cantidad, 
                descripcion, imagenUrl, thumbnailUrl, estado, controlaStock, tarifaIva, fkCategoria);
    }

    /**
     * Retorna nueva instancia con stock restaurado (para cancelaciones)
     */
    public Producto restaurarStock(int cantidad) {
        return new Producto(idproducto, nombre, precio, stockActual + cantidad, 
                descripcion, imagenUrl, thumbnailUrl, estado, controlaStock, tarifaIva, fkCategoria);
    }

    @Override
    public String toString() {
        return "Producto{" +
                "idproducto=" + idproducto +
                ", nombre='" + nombre + '\'' +
                ", precio=" + precio +
                ", stock=" + stockActual +
                ", categoria=" + (fkCategoria != null ? fkCategoria.getNombre() : "Sin categoría") +
                '}';
    }
}