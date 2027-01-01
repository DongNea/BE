package org.example.dongnea.common.s3;

import org.example.dongnea.config.AppProperties;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class S3UploaderTest {

    private final S3Client s3Client = mock(S3Client.class);
    private final S3Uploader uploader = new S3Uploader(s3Client, props());

    @Test
    void S3_파일만_삭제한다() {
        uploader.delete("https://lh3.googleusercontent.com/a/photo=s96-c");
        verifyNoInteractions(s3Client);

        uploader.delete("https://bucket.s3.ap-northeast-2.amazonaws.com/profile-images/a.png");
        verify(s3Client).deleteObject(DeleteObjectRequest.builder()
                .bucket("bucket").key("profile-images/a.png").build());
    }

    private static AppProperties props() {
        AppProperties props = new AppProperties();
        props.getS3().setBucket("bucket");
        props.getS3().setRegion("ap-northeast-2");
        return props;
    }
}
