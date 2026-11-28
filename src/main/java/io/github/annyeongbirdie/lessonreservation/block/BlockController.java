package io.github.annyeongbirdie.lessonreservation.block;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/** 예약 차단 시간: 관리자(마리)만. */
@RestController
@RequestMapping("/api/admin/blocked-periods")
public class BlockController {

	private final BlockService blockService;

	public BlockController(BlockService blockService) {
		this.blockService = blockService;
	}

	@PostMapping
	public ResponseEntity<BlockResponse> create(@Valid @RequestBody CreateBlockRequest request) {
		BlockResponse response = blockService.create(request);
		return ResponseEntity.created(URI.create("/api/admin/blocked-periods/" + response.id())).body(response);
	}

	@GetMapping
	public List<BlockResponse> list() {
		return blockService.list();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		blockService.delete(id);
		return ResponseEntity.noContent().build();
	}

}
