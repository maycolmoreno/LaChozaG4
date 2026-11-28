package com.lachozag4.pisip.dominio.entidades;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca el constructor que MapStruct debe usar cuando una entidad de dominio
 * tiene varios constructores (MapStruct reconoce cualquier anotacion llamada "Default").
 * Evita acoplar el dominio a MapStruct.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.CONSTRUCTOR)
public @interface Default {
}
