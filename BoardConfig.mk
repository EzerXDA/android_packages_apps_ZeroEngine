#
# SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
# SPDX-License-Identifier: Apache-2.0
#
# Include from the device's BoardConfig.mk, after BOARD_USES_QCOM_HARDWARE is set.

BOARD_VENDOR_SEPOLICY_DIRS += packages/apps/ZeroEngine/sepolicy/common
# zeroengined, the daemon that holds ZeroEngine's kernel writes (native/zeroengined)
SYSTEM_EXT_PUBLIC_SEPOLICY_DIRS += packages/apps/ZeroEngine/sepolicy/system_ext/public
SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS += packages/apps/ZeroEngine/sepolicy/system_ext/private
ifeq ($(BOARD_USES_QCOM_HARDWARE),true)
BOARD_VENDOR_SEPOLICY_DIRS += packages/apps/ZeroEngine/sepolicy/qcom
endif
