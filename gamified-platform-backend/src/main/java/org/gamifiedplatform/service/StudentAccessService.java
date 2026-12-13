package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.entity.Parent;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.repository.ParentRepository;
import org.gamifiedplatform.repository.StudentRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

/**
 * Enforces student-scoped authorization across AI, chat history, and recommendation endpoints.
 */
@Service
@RequiredArgsConstructor
public class StudentAccessService {

    private final StudentRepository studentRepo;
    private final ParentRepository parentRepo;

    public void assertCanAccessStudent(Authentication auth, Long targetStudentId) {
        if (auth == null || !auth.isAuthenticated() || targetStudentId == null) {
            throw new AccessDeniedException("Authentication is required to access student data");
        }

        if (hasRole(auth, "ROLE_ADMIN") || hasRole(auth, "ROLE_TEACHER")) {
            return;
        }

        if (hasRole(auth, "ROLE_STUDENT")) {
            Student current = studentRepo.findByEmail(auth.getName())
                    .orElseThrow(() -> new AccessDeniedException("Authenticated student profile not found"));
            if (!targetStudentId.equals(current.getStudentId())) {
                throw new AccessDeniedException("Students may only access their own learning data");
            }
            return;
        }

        if (hasRole(auth, "ROLE_PARENT")) {
            Parent parent = parentRepo.findByEmail(auth.getName())
                    .orElseThrow(() -> new AccessDeniedException("Authenticated parent profile not found"));
            Student child = studentRepo.findByParent_ParentId(parent.getParentId())
                    .orElseThrow(() -> new AccessDeniedException("Linked child profile not found"));
            if (!targetStudentId.equals(child.getStudentId())) {
                throw new AccessDeniedException("Parents may only access their own child's learning data");
            }
            return;
        }

        throw new AccessDeniedException("Insufficient permissions to access student data");
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role::equals);
    }
}
