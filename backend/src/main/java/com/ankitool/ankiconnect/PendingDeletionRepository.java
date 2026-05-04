package com.ankitool.ankiconnect;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface PendingDeletionRepository extends MongoRepository<PendingDeletion, String> {

    List<PendingDeletion> findAllByOrderByQueuedAtAsc();
}
