package com.socketexample.controller;

import com.socketexample.entity.Message;
import com.socketexample.repository.MessageRespository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/messages")
public class MessageController {
    private final MessageRespository messageRespository;


    public List<Message> getMessages(@PathVariable String chatId){
        return messageRespository.findByChatIdOrderByTimestampAsc(chatId);
    }

}
