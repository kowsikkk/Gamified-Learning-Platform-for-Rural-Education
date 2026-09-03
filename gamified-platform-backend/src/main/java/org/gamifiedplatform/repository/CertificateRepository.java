package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.Certificate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {
    List<Certificate> findByStudent_StudentId(Long studentId);
    Optional<Certificate> findByStudent_StudentIdAndCourse_CourseId(Long studentId, Long courseId);
    Optional<Certificate> findByCertificateNumber(String certificateNumber);
    Optional<Certificate> findByVerificationCode(String verificationCode);
}
