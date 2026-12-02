package com.farm.seedadviosory.data.model;

/**
 * A crop disease entry for the searchable knowledge base.
 */
public class DiseaseInfo {
    public final String crop;
    public final String name;
    public final String symptoms;
    public final String cause;
    public final String management;

    public DiseaseInfo(String crop, String name, String symptoms, String cause, String management) {
        this.crop = crop;
        this.name = name;
        this.symptoms = symptoms;
        this.cause = cause;
        this.management = management;
    }
}
