package fr._42.application;

import fr._42.repositories.UsersRepository;
import org.springframework.context.support.ClassPathXmlApplicationContext;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        try (ClassPathXmlApplicationContext context =
                     new ClassPathXmlApplicationContext("context.xml")) {
            for (String beanName : new String[] {
                    "usersRepositoryJdbc", "usersRepositoryJdbcTemplate"}) {
                UsersRepository repository = context.getBean(beanName, UsersRepository.class);
                System.out.println(beanName + ": " + repository.findAll());
            }
        }
    }
}
