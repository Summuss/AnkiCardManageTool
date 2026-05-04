package com.ankitool.repository;

import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.model.SyncState;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;

public interface CardRepository extends MongoRepository<Card, String> {

    List<Card> findAllByType(CardType type);

    List<Card> findBySyncState(SyncState syncState);

    List<Card> findBySyncStateIn(Collection<SyncState> syncStates);

    long countBySyncState(SyncState syncState);
}
