package com.socketexample.repository;

import com.socketexample.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRespository extends JpaRepository<Message, Long> {
    List<Message> findByChatIdOrderByTimestampAsc(String chatId);
}
