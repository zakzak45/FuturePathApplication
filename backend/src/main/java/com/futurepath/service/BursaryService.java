package com.futurepath.service;

import com.futurepath.dto.BursaryDTO;
import com.futurepath.entity.Bursary;
import com.futurepath.exception.ResourceNotFoundException;
import com.futurepath.repository.BursaryRepository;
import com.futurepath.repository.ApplicationRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BursaryService {
    private final BursaryRepository bursaryRepository;
    private final ApplicationRequestRepository requestRepository;

    @Transactional(readOnly = true)
    public List<BursaryDTO> getAllBursaries() {
        return bursaryRepository.findAllByOrderByNameAsc().stream().map(this::toDTO).toList();
    }

    @Transactional
    public BursaryDTO createBursary(BursaryDTO dto) {
        if (dto.getName() == null || dto.getName().isBlank()) {
            throw new IllegalArgumentException("Bursary name is required");
        }
        String name = dto.getName().trim();
        if (name.length() > 255) {
            throw new IllegalArgumentException("Bursary name must be 255 characters or fewer");
        }
        if (name.equalsIgnoreCase("NSFAS")) {
            throw new IllegalArgumentException("NSFAS is managed separately from the other bursary catalog");
        }
        if (bursaryRepository.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException("This bursary is already in the catalog");
        }
        Bursary bursary = new Bursary();
        bursary.setName(name);
        return toDTO(bursaryRepository.save(bursary));
    }

    @Transactional
    public void deleteBursary(Long id) {
        if (!bursaryRepository.existsById(id)) {
            throw new ResourceNotFoundException("Bursary", "id", id);
        }
        if (requestRepository.existsByBursaryPreferences_Id(id)) {
            throw new IllegalArgumentException("This bursary is already selected on a student request and cannot be removed");
        }
        bursaryRepository.deleteById(id);
    }

    private BursaryDTO toDTO(Bursary bursary) {
        BursaryDTO dto = new BursaryDTO();
        dto.setId(bursary.getId());
        dto.setName(bursary.getName());
        return dto;
    }
}
