package com.saludvital;

import com.saludvital.route.PreRegistrationRoute;
import org.apache.camel.main.Main;

public final class MainApp {

    private MainApp() {
    }

    public static void main(String[] args) throws Exception {
        Main main = new Main();
        main.configure().addRoutesBuilder(new PreRegistrationRoute("data"));
        main.run(args);
    }
}