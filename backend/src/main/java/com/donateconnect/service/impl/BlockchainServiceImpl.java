package com.donateconnect.service.impl;

import com.donateconnect.entity.BlockchainBlock;
import com.donateconnect.repository.BlockchainBlockRepository;
import com.donateconnect.service.BlockchainService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class BlockchainServiceImpl implements BlockchainService {

    public static final String GENESIS_PREVIOUS_HASH =
            "0000000000000000000000000000000000000000000000000000000000000000";

    private final BlockchainBlockRepository blockchainBlockRepository;

    @Override
    @Transactional
    public synchronized BlockchainBlock recordBlock(UUID donationId, String action) {
        BlockchainBlock latest = blockchainBlockRepository.findTopByOrderByBlockIndexDesc().orElse(null);

        long nextIndex = (latest != null) ? latest.getBlockIndex() + 1 : 0L;
        String previousHash = (latest != null) ? latest.getHash() : GENESIS_PREVIOUS_HASH;
        // Truncate to microseconds to match PostgreSQL TIMESTAMP precision for exact recomputation
        LocalDateTime timestamp = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        String normalizedAction = action != null ? action.trim().toUpperCase() : "UNKNOWN";

        String hash = computeHash(nextIndex, previousHash, timestamp, donationId, normalizedAction);

        BlockchainBlock block = BlockchainBlock.builder()
                .blockIndex(nextIndex)
                .previousHash(previousHash)
                .hash(hash)
                .donationId(donationId)
                .action(normalizedAction)
                .timestamp(timestamp)
                .build();

        BlockchainBlock saved = blockchainBlockRepository.save(block);
        log.info("Appended SHA-256 block #{} [{}] hash={}...", saved.getBlockIndex(), normalizedAction, hash.substring(0, 12));
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> verifyChain() {
        List<BlockchainBlock> blocks = blockchainBlockRepository.findAllByOrderByBlockIndexAsc();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalBlocks", blocks.size());
        result.put("verifiedAt", LocalDateTime.now());

        if (blocks.isEmpty()) {
            result.put("valid", true);
            result.put("message", "Ledger is empty — no blocks to verify.");
            return result;
        }

        String expectedPreviousHash = GENESIS_PREVIOUS_HASH;
        for (BlockchainBlock block : blocks) {
            if (!expectedPreviousHash.equals(block.getPreviousHash())) {
                result.put("valid", false);
                result.put("brokenAtIndex", block.getBlockIndex());
                result.put("message", "Broken hash chain link detected at block #" + block.getBlockIndex());
                return result;
            }

            LocalDateTime normalizedTs = block.getTimestamp() != null
                    ? block.getTimestamp().truncatedTo(ChronoUnit.MICROS)
                    : null;
            String recomputed = computeHash(
                    block.getBlockIndex(),
                    block.getPreviousHash(),
                    normalizedTs,
                    block.getDonationId(),
                    block.getAction()
            );

            if (!recomputed.equals(block.getHash())) {
                result.put("valid", false);
                result.put("brokenAtIndex", block.getBlockIndex());
                result.put("message", "SHA-256 hash mismatch (possible data tampering) at block #" + block.getBlockIndex());
                return result;
            }

            expectedPreviousHash = block.getHash();
        }

        result.put("valid", true);
        result.put("message", "All " + blocks.size() + " SHA-256 blocks verified — chain integrity intact.");
        return result;
    }

    public static String computeHash(
            long blockIndex,
            String previousHash,
            LocalDateTime timestamp,
            UUID donationId,
            String action
    ) {
        String payload = blockIndex + "|" + previousHash + "|" + timestamp + "|" + donationId + "|" + action;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encoded);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
