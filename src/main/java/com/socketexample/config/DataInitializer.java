package com.socketexample.config;

import com.socketexample.entity.Users;
import com.socketexample.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@RequiredArgsConstructor
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;

    @Override
    public void run(String... args) throws Exception {

        // clear existing data
        userRepository.deleteAll();

        // add some initial users
        Users user1 = new Users();
        user1.setUsername("Daxin");
        userRepository.save(user1);

        Users user2 = new Users();
        user2.setUsername("Tudu");
        userRepository.save(user2);

    }
}
