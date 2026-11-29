package com.bosshi.maeul.gacha.admin;

import com.bosshi.maeul.gacha.entity.PrizeQr;
import com.bosshi.maeul.gacha.service.PrizeQrService;
import com.bosshi.maeul.gacha.service.QrImageService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("PrizeQrAdminImageController 테스트")
class PrizeQrAdminImageControllerTest {

    private final PrizeQrService prizeQrService = mock(PrizeQrService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new PrizeQrAdminImageController(prizeQrService, new QrImageService())).build();

    @Test
    @DisplayName("상품 QR 코드를 PNG 로 돌려주고 download 가 있으면 첨부 파일로 내려준다")
    void servesPngAndDownload() throws Exception {
        when(prizeQrService.qr(7L)).thenReturn(PrizeQr.builder().id(7L).code("GP-abc").build());

        byte[] viewed = mvc.perform(get("/admin/prize-qrs/7/qr.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().doesNotExist("Content-Disposition"))
                .andReturn().getResponse().getContentAsByteArray();

        mvc.perform(get("/admin/prize-qrs/7/qr.png").param("download", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"prize-qr-7.png\""));

        assertThat(viewed).startsWith((byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G');
    }
}
