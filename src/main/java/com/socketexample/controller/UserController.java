package com.socketexample.controller;

import com.socketexample.entity.Users;
import com.socketexample.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;

    @PostMapping()
    public Users createUser(@RequestBody Users users){
        return userRepository.save(users);
    }

    public List<Users> getAllUsers(){
        return userRepository.findAll();
    }

}
