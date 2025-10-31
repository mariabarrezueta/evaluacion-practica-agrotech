package com.agrotech;

import org.apache.camel.main.Main;
import org.h2.jdbcx.JdbcDataSource;

public class App {
    public static void main(String[] args) throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:file:./database/agrotech;AUTO_SERVER=TRUE");
        ds.setUser("sa");
        ds.setPassword("");

        Main main = new Main();
        main.bind("sharedDS", ds);
        main.configure().addRoutesBuilder(new Routes(ds));
        main.run(args);
    }
}
