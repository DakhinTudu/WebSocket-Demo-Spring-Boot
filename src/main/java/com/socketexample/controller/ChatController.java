package com.socketexample.controller;


import com.socketexample.entity.Message;
import com.socketexample.entity.Users;
import com.socketexample.repository.MessageRespository;
import com.socketexample.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class ChatController{

    private final SimpMessagingTemplate simpMessagingTemplate;
    private final UserRepository userRepository;
    private final MessageRespository messageRespository;


    @MessageMapping("/chat.send")
    public void sendMessage(Message message){

        // validate user

        Users users = userRepository.findById(message.getSenderId())
                .orElseThrow(()-> new RuntimeException("User Not Found"));

        // Build message
        Message msg = new Message();
        msg.setSenderId(users.getId());
        msg.setSenderName(users.getUsername());
        msg.setContent(message.getContent());
        msg.setChatId(message.getChatId());
        msg.setTimestamp(System.currentTimeMillis());

        // save to db
        messageRespository.save(msg);

        // send to subscriber
        simpMessagingTemplate.convertAndSend("/topic/chat/"+message.getChatId(),msg);
    }
}
