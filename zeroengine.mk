#
# SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
# SPDX-License-Identifier: Apache-2.0
#

PRODUCT_PACKAGES += \
    ZeroEngine

# zeroengined: ZeroEngine's kernel writes and game skin loop in a process of their own. ZeroEngine
# only does them in its own process while zeroengined is down.
PRODUCT_PACKAGES += \
    zeroengined
