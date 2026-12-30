package com.showpass.service;

public interface QrCodeService {

    byte[] generateQrCode(String content, int width, int height);
}