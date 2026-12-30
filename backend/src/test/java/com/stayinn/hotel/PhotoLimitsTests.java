package com.stayinn.hotel;

import com.stayinn.auth.AuthFailure;
import java.nio.file.*;
import java.util.List;
import javax.imageio.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PhotoLimitsTests {
    @Test void installedDecoders() {
        for (String format:List.of("jpeg","png","webp"))
            assertTrue(ImageIO.getImageReadersByFormatName(format).hasNext(),format);
    }

    @Test void bothAxesAreCheckedBeforeDecoding() throws Exception {
        var photo=new MockMultipartFile("files","cover.jpg","image/jpeg",
            Files.readAllBytes(Path.of("../frontend/public/resort.jpg")));
        // Supply the original decoded JPEG with simulated dimension metadata.
        var reader=mock(ImageReader.class);
        when(reader.getFormatName()).thenReturn("jpeg");
        when(reader.read(0)).thenReturn(ImageIO.read(photo.getInputStream()));
        doReturn(4097,4096,4096).when(reader).getWidth(0);
        doReturn(4097,4096).when(reader).getHeight(0);
        try (var registry=mockStatic(ImageIO.class)) {
            registry.when(()->ImageIO.getImageReaders(any(Object.class))).thenAnswer(call->List.of(reader).iterator());
            assertThrows(AuthFailure.class,()->PropertyImages.validate(photo));
            assertThrows(AuthFailure.class,()->PropertyImages.validate(photo));
            verify(reader,never()).read(0);
            assertEquals("image/jpeg",PropertyImages.validate(photo));
        }
    }
}
