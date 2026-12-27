package com.donateconnect.service;

import com.donateconnect.entity.BlockchainBlock;
import com.donateconnect.repository.BlockchainBlockRepository;
import com.donateconnect.service.impl.BlockchainServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BlockchainServiceTest {

    @Mock
    private BlockchainBlockRepository blockchainBlockRepository;

    @InjectMocks
    private BlockchainServiceImpl blockchainService;

    @Test
    void recordBlock_GenesisBlock_ShouldUseZeroPreviousHashAndValidSha256() {
        UUID donationId = UUID.randomUUID();
        when(blockchainBlockRepository.findTopByOrderByBlockIndexDesc()).thenReturn(Optional.empty());
        when(blockchainBlockRepository.save(any(BlockchainBlock.class))).thenAnswer(inv -> inv.getArgument(0));

        BlockchainBlock block = blockchainService.recordBlock(donationId, "CREATED");

        assertEquals(0L, block.getBlockIndex());
        assertEquals(BlockchainServiceImpl.GENESIS_PREVIOUS_HASH, block.getPreviousHash());
        assertEquals(64, block.getHash().length());
        String expected = BlockchainServiceImpl.computeHash(
                0L, BlockchainServiceImpl.GENESIS_PREVIOUS_HASH, block.getTimestamp(), donationId, "CREATED");
        assertEquals(expected, block.getHash());
    }

    @Test
    void recordBlock_SubsequentBlock_ShouldChainPreviousHash() {
        UUID d1 = UUID.randomUUID();
        LocalDateTime ts = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        String genesisHash = BlockchainServiceImpl.computeHash(
                0L, BlockchainServiceImpl.GENESIS_PREVIOUS_HASH, ts, d1, "CREATED");
        BlockchainBlock genesis = BlockchainBlock.builder()
                .blockIndex(0L)
                .previousHash(BlockchainServiceImpl.GENESIS_PREVIOUS_HASH)
                .hash(genesisHash)
                .donationId(d1)
                .action("CREATED")
                .timestamp(ts)
                .build();

        when(blockchainBlockRepository.findTopByOrderByBlockIndexDesc()).thenReturn(Optional.of(genesis));
        when(blockchainBlockRepository.save(any(BlockchainBlock.class))).thenAnswer(inv -> inv.getArgument(0));

        BlockchainBlock second = blockchainService.recordBlock(d1, "ACCEPTED");

        assertEquals(1L, second.getBlockIndex());
        assertEquals(genesisHash, second.getPreviousHash());
        assertEquals(64, second.getHash().length());
    }

    @Test
    void verifyChain_ValidBlocks_ShouldReturnTrue() {
        UUID d1 = UUID.randomUUID();
        LocalDateTime t0 = LocalDateTime.now().minusMinutes(5).truncatedTo(ChronoUnit.MICROS);
        LocalDateTime t1 = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        String h0 = BlockchainServiceImpl.computeHash(0L, BlockchainServiceImpl.GENESIS_PREVIOUS_HASH, t0, d1, "CREATED");
        String h1 = BlockchainServiceImpl.computeHash(1L, h0, t1, d1, "DELIVERED");

        BlockchainBlock b0 = BlockchainBlock.builder()
                .blockIndex(0L).previousHash(BlockchainServiceImpl.GENESIS_PREVIOUS_HASH).hash(h0)
                .donationId(d1).action("CREATED").timestamp(t0).build();
        BlockchainBlock b1 = BlockchainBlock.builder()
                .blockIndex(1L).previousHash(h0).hash(h1)
                .donationId(d1).action("DELIVERED").timestamp(t1).build();

        when(blockchainBlockRepository.findAllByOrderByBlockIndexAsc()).thenReturn(List.of(b0, b1));

        Map<String, Object> result = blockchainService.verifyChain();
        assertEquals(true, result.get("valid"));
        assertEquals(2, result.get("totalBlocks"));
    }

    @Test
    void verifyChain_TamperedAction_ShouldDetectTampering() {
        UUID d1 = UUID.randomUUID();
        LocalDateTime t0 = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        String h0 = BlockchainServiceImpl.computeHash(0L, BlockchainServiceImpl.GENESIS_PREVIOUS_HASH, t0, d1, "CREATED");

        BlockchainBlock tampered = BlockchainBlock.builder()
                .blockIndex(0L).previousHash(BlockchainServiceImpl.GENESIS_PREVIOUS_HASH).hash(h0)
                .donationId(d1).action("DELIVERED") // Altered directly in DB!
                .timestamp(t0).build();

        when(blockchainBlockRepository.findAllByOrderByBlockIndexAsc()).thenReturn(List.of(tampered));

        Map<String, Object> result = blockchainService.verifyChain();
        assertEquals(false, result.get("valid"));
        assertEquals(0L, result.get("brokenAtIndex"));
    }
}
