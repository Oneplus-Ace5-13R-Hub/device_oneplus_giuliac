#
# Copyright (C) 2021-2026 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# AAPT
PRODUCT_AAPT_CONFIG := normal
PRODUCT_AAPT_PREF_CONFIG := xxxhdpi

# Alert slider
PRODUCT_PACKAGES += \
    KeyHandler \
    tri-state-key-calibrate

# Audio
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/audio/audio_policy_volumes.xml:$(TARGET_COPY_OUT_VENDOR)/etc/audio_policy_volumes.xml \
    $(LOCAL_PATH)/configs/audio/default_volume_tables.xml:$(TARGET_COPY_OUT_VENDOR)/etc/default_volume_tables.xml

# Boot animation
TARGET_SCREEN_HEIGHT := 2780
TARGET_SCREEN_WIDTH := 1264

# Display
# Panel brightness / auto-brightness mapping. Install it for every display ID
# used by the Ace 5 panel variants in the stock ROM, plus the generic DSI port
# fallback, so DisplayDeviceConfig always picks up the stock nits mapping.
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/display/displayconfig.xml:$(TARGET_COPY_OUT_VENDOR)/etc/displayconfig/display_id_4630946450791512195.xml \
    $(LOCAL_PATH)/configs/display/displayconfig.xml:$(TARGET_COPY_OUT_VENDOR)/etc/displayconfig/display_id_4630946614210407555.xml \
    $(LOCAL_PATH)/configs/display/displayconfig.xml:$(TARGET_COPY_OUT_VENDOR)/etc/displayconfig/display_id_4630946994637926275.xml \
    $(LOCAL_PATH)/configs/display/displayconfig.xml:$(TARGET_COPY_OUT_VENDOR)/etc/displayconfig/display_id_4630947039571902850.xml \
    $(LOCAL_PATH)/configs/display/displayconfig.xml:$(TARGET_COPY_OUT_VENDOR)/etc/displayconfig/display_id_4630946652107814787.xml \
    $(LOCAL_PATH)/configs/display/displayconfig.xml:$(TARGET_COPY_OUT_VENDOR)/etc/displayconfig/display_port_130.xml \
    $(LOCAL_PATH)/configs/display/displayconfig.xml:$(TARGET_COPY_OUT_VENDOR)/etc/displayconfig/display_port_131.xml

# Display calibration and brightness configuration consumed by the OPlus
# display features (DC dimming, eye protection, brightness curves, HDR/SVI).
# Stock keeps most of these under /my_product/vendor/etc, which does not exist
# on Lineage; install them at the same path in the root of the system image.
# The Apollo list is also installed to /vendor/etc by the vendor tree; this is
# the /my_product copy the display hardware composer looks up.
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/display/my_product/display_apollo_list_AA577_P_3_A0020_dsc_cmd_mode_panel.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/display_apollo_list_AA577_P_3_A0020_dsc_cmd_mode_panel.xml \
    $(LOCAL_PATH)/configs/display/my_product/display_brightness_app_list.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/display_brightness_app_list.xml \
    $(LOCAL_PATH)/configs/display/my_product/display_brightness_config_P_3.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/display_brightness_config_P_3.xml \
    $(LOCAL_PATH)/configs/display/my_product/multimedia_display_brightness_config.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/multimedia_display_brightness_config.xml \
    $(LOCAL_PATH)/configs/display/my_product/multimedia_display_feature_config.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/multimedia_display_feature_config.xml \
    $(LOCAL_PATH)/configs/display/my_product/multimedia_display_trackpoint_config.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/multimedia_display_trackpoint_config.xml \
    $(LOCAL_PATH)/configs/display/my_product/multimedia_display_uir_config.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/multimedia_display_uir_config.xml \
    $(LOCAL_PATH)/configs/display/my_product/multimedia_display_voltage_limit.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/multimedia_display_voltage_limit.xml \
    $(LOCAL_PATH)/configs/display/my_product/oplus_precache_configs.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/oplus_precache_configs.xml \
    $(LOCAL_PATH)/configs/display/my_product/p_3_a0020_sensor_lock.xml:$(TARGET_COPY_OUT_ROOT)/my_product/vendor/etc/p_3_a0020_sensor_lock.xml

# Per-panel display color/eye-protection data installed in /odm/etc by stock.
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/display/odm/p_3_a0020_backlight_data.xml:$(TARGET_COPY_OUT_ODM)/etc/p_3_a0020_backlight_data.xml \
    $(LOCAL_PATH)/configs/display/odm/p_3_a0020_cinema_eyeprotect_data.xml:$(TARGET_COPY_OUT_ODM)/etc/p_3_a0020_cinema_eyeprotect_data.xml \
    $(LOCAL_PATH)/configs/display/odm/p_3_a0020_colorful_eyeprotect_data.xml:$(TARGET_COPY_OUT_ODM)/etc/p_3_a0020_colorful_eyeprotect_data.xml \
    $(LOCAL_PATH)/configs/display/odm/p_3_a0020_eyeprotect_data.xml:$(TARGET_COPY_OUT_ODM)/etc/p_3_a0020_eyeprotect_data.xml \
    $(LOCAL_PATH)/configs/display/odm/p_3_a0020_srgb_eyeprotect_data.xml:$(TARGET_COPY_OUT_ODM)/etc/p_3_a0020_srgb_eyeprotect_data.xml

# OPlus display sysfs permissions (LTPO min_fps / AOD / dimming / HBM).
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/init/hw/init.oplus.display.rc:$(TARGET_COPY_OUT_ODM)/etc/init/hw/init.oplus.display.rc

# LTM platform license referenced by init.oplus.display.rc for the SM8635/SM8650
# panel tuning.
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/display/2025-03-17_platform_RSA_SM8635_license_a6f644da-0221-4cb4-ab44-a7d8397b3d13.pfm:$(TARGET_COPY_OUT_VENDOR)/etc/2025-03-17_platform_RSA_SM8635_license_a6f644da-0221-4cb4-ab44-a7d8397b3d13.pfm

# Camera media profiles (fix for camcorder profile params crash)
PRODUCT_COPY_FILES += \
    vendor/oneplus/giuliac/proprietary/odm/etc/camera/media_profiles.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_profiles.xml

# Dolby Vision
$(call soong_config_set_bool,dolby_vision,target_supports_dolby_vision,true)

# HIDL
PRODUCT_PACKAGES += \
    android.hidl.allocator@1.0-service \
    hwservicemanager

# Keymint
PRODUCT_PACKAGES += \
    android.hardware.security.keymint3-service.strongbox.nxp \
    android.hardware.weaver-service.nxp

# LiveDisplay
$(call soong_config_set_bool,OPLUS_LINEAGE_LIVEDISPLAY_HAL,ENABLE_SE,false)

# OPlus Camera
$(call inherit-product-if-exists, vendor/oplus/camera/giuliac/opluscamera.mk)

# Do not ship Aperture camera app; OplusCamera replaces it
PRODUCT_PACKAGES := $(filter-out Aperture,$(PRODUCT_PACKAGES))

# Overlays
DEVICE_PACKAGE_OVERLAYS += \
    $(LOCAL_PATH)/overlay-lineage

PRODUCT_PACKAGES += \
    KeyHandlerResTarget \
    OPlusFrameworksResTarget \
    OPlusSettingsProviderResTarget \
    OPlusSettingsResTarget \
    OPlusSystemUIResTarget \
    OPlusWifiResTarget

# Shipping API
PRODUCT_SHIPPING_API_LEVEL := 35

# Soong namespaces
PRODUCT_SOONG_NAMESPACES += \
    $(LOCAL_PATH)

# Touch features
$(call soong_config_set_bool,OPLUS_LINEAGE_TOUCH_HAL,ENABLE_GM,true)
$(call soong_config_set,OPLUS_LINEAGE_TOUCH_HAL,HTPR_ENABLE_NODE,REPORT_RATE_NODE)
$(call soong_config_set,OPLUS_LINEAGE_TOUCH_HAL,HTPR_ENABLE_VALUE,6)

# Vibrator
PRODUCT_PACKAGES += \
    vendor.qti.hardware.vibrator.service

$(call soong_config_set_bool,qti_vibrator,use_effect_stream,true)
$(call soong_config_set,qti_vibrator,effect_lib,libqtivibratoreffect.oplus.giuliac)

# WiFi firmware symlinks
PRODUCT_PACKAGES += \
    firmware_wlan_mac.bin_symlink \
    firmware_WCNSS_qcom_cfg.ini_symlink

# AudioX (app independiente en el cajón de aplicaciones, aparte de DeviceSettings)
PRODUCT_PACKAGES += \
    AudioX

# Inherit from the common OEM chipset makefile.
$(call inherit-product, device/oneplus/sm8650-common/common.mk)

# Inherit from the proprietary files makefile.
$(call inherit-product, vendor/oneplus/giuliac/giuliac-vendor.mk)
