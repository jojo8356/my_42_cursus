package fr._42.orm;

import fr._42.models.User;
import org.hsqldb.jdbc.JDBCDataSource;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        JDBCDataSource dataSource = new JDBCDataSource();
        dataSource.setUrl("jdbc:hsqldb:mem:orm_demo;shutdown=true");
        dataSource.setUser("SA");
        dataSource.setPassword("");
        OrmManager manager = new OrmManager(dataSource, User.class);
        User user = new User(null, "Ada", "Lovelace", 36, 99.5, true);
        manager.save(user);
        System.out.println(manager.findById(user.getId(), User.class));
    }
}
