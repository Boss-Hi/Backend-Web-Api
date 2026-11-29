package com.bosshi.maeul.gacha.admin;

import com.bosshi.maeul.gacha.service.PrizeQrService;
import com.bosshi.maeul.gacha.service.QrImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * KraftAdmin 화면에서 상품 QR 이미지를 보고 내려받는다.
 * /admin/* 는 KraftAdmin 세션 필터가 지키므로 JWT 가 아니라 KraftAdmin 로그인 세션으로 접근한다.
 */
@RestController
@RequestMapping("/admin/prize-qrs")
@RequiredArgsConstructor
public class PrizeQrAdminImageController {

    private final PrizeQrService prizeQrService;
    private final QrImageService qrImageService;

    @GetMapping("/{prizeQrId}/qr.png")
    public ResponseEntity<byte[]> qrImage(@PathVariable Long prizeQrId, @RequestParam(defaultValue = "false") boolean download) {
        ResponseEntity.BodyBuilder response = ResponseEntity.ok().contentType(MediaType.IMAGE_PNG);
        if (download) {
            response.header(HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment().filename("prize-qr-" + prizeQrId + ".png").build().toString());
        }
        return response.body(qrImageService.png(prizeQrService.qr(prizeQrId).getCode()));
    }
}
