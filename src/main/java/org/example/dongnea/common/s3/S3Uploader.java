package org.example.dongnea.common.s3;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.dongnea.config.AppProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class S3Uploader {

    private final S3Client s3Client;
    private final AppProperties props;

    public String uploadCustomImage(byte[] png) {
        return uploadPng(png, "items/custom/");
    }

    public String uploadSignatureImage(byte[] png) {
        return uploadPng(png, "items/signature/");
    }

    private String uploadPng(byte[] png, String prefix) {
        String key = prefix + UUID.randomUUID() + ".png";
        var request = PutObjectRequest.builder().bucket(props.getS3().getBucket())
                .key(key).contentType("image/png");
        if (prefix.equals("items/signature/")) {
            request.overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(20)));
        }
        s3Client.putObject(request.build(), RequestBody.fromBytes(png));
        return "https://" + props.getS3().getBucket() + ".s3." + props.getS3().getRegion()
                + ".amazonaws.com/" + key;
    }

    public String upload(MultipartFile file, String dirName) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("업로드할 파일이 비어있습니다.");
        }

        String originalFilename = file.getOriginalFilename();
        String safeFilename = cleanFilename(originalFilename);
        String storeFileName = dirName + "/" + UUID.randomUUID() + "_" + safeFilename;

        try {
            var putObjectRequest = PutObjectRequest.builder()
                    .bucket(props.getS3().getBucket())
                    .key(storeFileName)
                    .contentType(file.getContentType());
            if ("receipts".equals(dirName)) {
                putObjectRequest.overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(20)));
            }

            s3Client.putObject(
                    putObjectRequest.build(),
                    RequestBody.fromInputStream(file.getInputStream(), file.getSize())
            );

            // S3에 업로드된 객체의 URL 반환
            return String.format("https://%s.s3.%s.amazonaws.com/%s",
                    props.getS3().getBucket(),
                    props.getS3().getRegion(),
                    storeFileName);

        } catch (IOException e) {
            throw new RuntimeException("S3 파일 업로드에 실패했습니다.", e);
        }
    }

    public void delete(String fileUrl) {
        // 구글 프로필 이미지처럼 S3에 없는 파일은 삭제 대상이 아님
        if (fileUrl == null || !fileUrl.contains(".amazonaws.com/")) {
            return;
        }

        try {
            String key = extractKeyFromUrl(fileUrl);

            var deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(props.getS3().getBucket())
                    .key(key);
            if (key.startsWith("receipts/") || key.startsWith("items/signature/")) {
                deleteObjectRequest.overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(5)));
            }

            s3Client.deleteObject(deleteObjectRequest.build());
            log.info("S3 파일 삭제 완료: {}", key);
        } catch (Exception e) {
            log.error("S3 파일 삭제 실패: {}", fileUrl, e);
        }
    }

    // S3 URL에서 Key(경로 + 파일명)를 추출해주는 헬퍼 메서드
    private String extractKeyFromUrl(String fileUrl) {
        String prefix = String.format("https://%s.s3.%s.amazonaws.com/",
                props.getS3().getBucket(),
                props.getS3().getRegion());

        if (fileUrl.startsWith(prefix)) {
            return fileUrl.substring(prefix.length());
        }

        int slashIndex = fileUrl.indexOf(".amazonaws.com/");
        if (slashIndex != -1) {
            return fileUrl.substring(slashIndex + ".amazonaws.com/".length());
        }

        return fileUrl;
    }

    private String cleanFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "file";
        }
        // 한글, 공백 등 URL에 그대로 쓸 수 없는 문자를 언더스코어(_)로 치환
        return originalFilename.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
