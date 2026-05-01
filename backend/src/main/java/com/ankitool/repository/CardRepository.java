package com.ankitool.repository;

import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface CardRepository extends MongoRepository<Card, String> {

    List<Card> findAllByType(CardType type);
}
