package com.donateconnect.service;

import com.donateconnect.entity.BlockchainBlock;

import java.util.Map;
import java.util.UUID;

public interface BlockchainService {

    /**
     * Append a new SHA-256 hash-chained audit block linked to the previous block.
     */
    BlockchainBlock recordBlock(UUID donationId, String action);

    /**
     * Recompute every block's SHA-256 hash and previousHash linkage to detect tampering.
     */
    Map<String, Object> verifyChain();
}
