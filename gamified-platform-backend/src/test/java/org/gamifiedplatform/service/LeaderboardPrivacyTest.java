package org.gamifiedplatform.service;

import org.gamifiedplatform.controller.LeaderboardController;
import org.gamifiedplatform.dto.LeaderboardEntryDto;
import org.gamifiedplatform.entity.Parent;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.StudentRepository;
import org.gamifiedplatform.response.ApiResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaderboardPrivacyTest {

    @Mock private StudentRepository studentRepo;
    @InjectMocks private LeaderboardController controller;

    @Test
    void leaderboard_UsesDbSortingTieAwareRanksAndExcludesPii() {
        Parent secretParent = Parent.builder().email("parent@secret.com").mobile("9999999999").build();
        Student sTop = Student.builder().studentId(2L).name("Priya Devi").email("priya@secret.com")
                .xp(250).level(3).avatar("girl").profileFrame("silver").build();
        Student sTie = Student.builder().studentId(3L).name("Kavi Raj").email("kavi@secret.com")
                .xp(250).level(2).avatar("owl").profileFrame("bronze").build();
        Student sThird = Student.builder().studentId(1L).name("Arun Kumar").email("arun@secret.com")
                .village("SecretVillage").school("SecretSchool").xp(100).level(2).avatar("robot").profileFrame("gold").parent(secretParent).build();

        when(studentRepo.findAllByOrderByXpDescLevelDescStudentIdAsc(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(sTop, sTie, sThird)));
        when(studentRepo.countByXpGreaterThan(250)).thenReturn(0L);
        when(studentRepo.countByXpGreaterThan(100)).thenReturn(2L);

        ResponseEntity<ApiResponse<List<LeaderboardEntryDto>>> response = controller.getLeaderboard(0, 50);
        List<LeaderboardEntryDto> list = response.getBody().getData();

        assertEquals(3, list.size());
        assertEquals(1, list.get(0).getRank());
        assertEquals("Priya D.", list.get(0).getDisplayName());
        assertEquals(1, list.get(1).getRank(), "Tied XP should share competition rank 1");
        assertEquals("Kavi R.", list.get(1).getDisplayName());
        assertEquals(3, list.get(2).getRank(), "Next rank after two #1 ties must be #3");
        assertEquals("Arun K.", list.get(2).getDisplayName());
    }
}
