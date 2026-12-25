package org.gamifiedplatform.service;

import org.gamifiedplatform.controller.LeaderboardController;
import org.gamifiedplatform.dto.LeaderboardEntryDto;
import org.gamifiedplatform.entity.Parent;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.response.ApiResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaderboardPrivacyTest {

    @Mock private StudentService studentService;
    @InjectMocks private LeaderboardController controller;

    @Test
    void leaderboard_ReturnsSafeDtosSortedByXpWithoutPii() {
        Parent secretParent = Parent.builder().email("parent@secret.com").mobile("9999999999").build();
        Student s1 = Student.builder().studentId(1L).name("Arun Kumar").email("arun@secret.com")
                .village("SecretVillage").school("SecretSchool").xp(100).level(2).avatar("robot").profileFrame("gold").parent(secretParent).build();
        Student s2 = Student.builder().studentId(2L).name("Priya Devi").email("priya@secret.com")
                .xp(250).level(3).avatar("girl").profileFrame("silver").build();

        when(studentService.getAllStudents()).thenReturn(List.of(s1, s2));

        ResponseEntity<ApiResponse<List<LeaderboardEntryDto>>> response = controller.getLeaderboard();
        List<LeaderboardEntryDto> list = response.getBody().getData();

        assertEquals(2, list.size());
        assertEquals(1, list.get(0).getRank());
        assertEquals("Priya D.", list.get(0).getDisplayName());
        assertEquals(250, list.get(0).getXp());
        assertEquals(2, list.get(1).getRank());
        assertEquals("Arun K.", list.get(1).getDisplayName());
        assertEquals("robot", list.get(1).getAvatar());
    }
}
