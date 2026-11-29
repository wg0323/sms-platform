package com.company.sms.module.channel.service;
import com.company.sms.module.channel.service.ChannelService;
import com.company.sms.module.channel.service.impl.ChannelServiceImpl;
import com.company.sms.module.channel.mapper.SmsChannelMapper;
import com.company.sms.module.channel.model.SmsChannel;

import com.company.sms.common.BizException;
import com.company.sms.common.model.Provider;
import com.company.sms.common.model.SmsType;
import com.company.sms.infra.crypto.SecretCipher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChannelServiceTest {

    private final SmsChannelMapper mapper = mock(SmsChannelMapper.class);
    private final SecretCipher cipher = new SecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private final ObjectMapper json = new ObjectMapper();
    private final ChannelService service = new ChannelServiceImpl(mapper, cipher, json);

    private SmsChannel storedChannel() throws Exception {
        SmsChannel channel = new SmsChannel();
        channel.id = 3L;
        channel.provider = "ALIYUN";
        channel.name = "阿里云主通道";
        channel.supportedTypes = "VERIFY";
        channel.priority = 10;
        channel.qpsLimit = 50;
        channel.status = 1;
        channel.configEnc = cipher.encrypt(json.writeValueAsString(Map.of(
            "accessKeyId", "ak", "accessKeySecret", "sk-123", "endpoint", "https://dysmsapi.aliyuncs.com")));
        return channel;
    }

    @Test
    void create_encrypts_config_and_masks_secret_on_list() throws Exception {
        doAnswer(inv -> {
            ((SmsChannel) inv.getArgument(0)).id = 3L;
            return 1;
        }).when(mapper).insert(any(SmsChannel.class));

        long id = service.create(Provider.ALIYUN, "阿里云主通道",
            Map.of("accessKeyId", "ak", "accessKeySecret", "sk-123",
                "endpoint", "https://dysmsapi.aliyuncs.com"),
            List.of(SmsType.VERIFY), 10, 50);
        assertThat(id).isEqualTo(3L);

        when(mapper.listAll()).thenReturn(List.of(storedChannel()));
        ChannelService.ChannelView view = service.listMasked().get(0);
        assertThat(view.config())
            .containsEntry("accessKeySecret", "******")
            .containsEntry("accessKeyId", "ak");
    }

    @Test
    void configOf_returns_decrypted_map() throws Exception {
        when(mapper.findById(3L)).thenReturn(storedChannel());
        assertThat(service.configOf(3L)).containsEntry("accessKeySecret", "sk-123");
    }

    @Test
    void configOf_disabled_channel_throws_50001() {
        when(mapper.findById(3L)).thenReturn(null);
        assertThatThrownBy(() -> service.configOf(3L))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(50001);
    }

    @Test
    void update_keeps_masked_secret_and_preserves_status() throws Exception {
        when(mapper.findById(3L)).thenReturn(storedChannel());

        service.update(3L, "阿里云主通道-改",
            Map.of("accessKeyId", "ak", "accessKeySecret", "******",
                "endpoint", "https://dysmsapi.aliyuncs.com"),
            List.of(SmsType.VERIFY, SmsType.NOTIFY), 20, 80);

        verify(mapper).update(argThat(channel ->
            channel.status == 1 && channel.qpsLimit == 80
                && cipher.decrypt(channel.configEnc).contains("\"accessKeySecret\":\"sk-123\"")));
    }

    @Test
    void update_replaces_secret_when_real_value_given() throws Exception {
        when(mapper.findById(3L)).thenReturn(storedChannel());

        service.update(3L, "阿里云主通道",
            Map.of("accessKeyId", "ak", "accessKeySecret", "sk-new"),
            List.of(SmsType.VERIFY), 10, 50);

        verify(mapper).update(argThat(channel ->
            cipher.decrypt(channel.configEnc).contains("\"accessKeySecret\":\"sk-new\"")));
    }

    @Test
    void update_unknown_channel_throws_40005() {
        when(mapper.findById(404L)).thenReturn(null);
        assertThatThrownBy(() -> service.update(404L, "x", Map.of("k", "v"),
            List.of(SmsType.VERIFY), 1, 1))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(40005);
    }

    @Test
    void delete_with_references_throws_50004() throws Exception {
        when(mapper.findById(3L)).thenReturn(storedChannel());
        when(mapper.countReferences(3L)).thenReturn(2L);

        assertThatThrownBy(() -> service.delete(3L))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(50004);
        verify(mapper, never()).delete(anyLong());
    }

    @Test
    void delete_without_references_removes_channel() throws Exception {
        when(mapper.findById(3L)).thenReturn(storedChannel());
        when(mapper.countReferences(3L)).thenReturn(0L);

        service.delete(3L);

        verify(mapper).delete(3L);
    }

    @Test
    void updateStatus_changes_status() throws Exception {
        when(mapper.findById(3L)).thenReturn(storedChannel());

        service.updateStatus(3L, 0);

        verify(mapper).updateStatus(3L, 0);
    }
}
