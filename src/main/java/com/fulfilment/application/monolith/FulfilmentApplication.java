package com.fulfilment.application.monolith;

import io.quarkus.runtime.Quarkus;
import io.quarkus.runtime.annotations.QuarkusMain;

@QuarkusMain
public class FulfilmentApplication {
    public static void main(String... args) {
        // start the Quarkus application; this is the standard entry point when
        // running the packaged jar or during development with `java -jar`.
        Quarkus.run(args);
    }
}
