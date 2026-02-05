/**
 * The main module for IOZE Toolkit.
 * Exports utilities, scaffolding, and FX components.
 */
module net.ioze.toolkit {
    requires java.sql;
    requires static lombok;

    requires org.jdbi.v3.core;
    requires org.jdbi.v3.sqlobject;
    requires io.javalin;
    requires com.fasterxml.jackson.databind;
    requires retrofit2;
    requires retrofit2.converter.jackson;
    requires org.apache.poi.ooxml;
    requires org.apache.poi.poi;
    requires spring.security.crypto;
    requires spring.jcl;
    requires com.github.librepdf.openpdf;
    requires jjwt.api;
    requires com.fasterxml.jackson.dataformat.csv;
    requires javalin.openapi.plugin;
    requires javalin.swagger.plugin;
    requires openapi.specification;
    requires okhttp3;

    exports net.ioze.toolkit.scaffold;
    exports net.ioze.toolkit.util;
    exports net.ioze.toolkit.fx;

    uses java.sql.Driver;
}
