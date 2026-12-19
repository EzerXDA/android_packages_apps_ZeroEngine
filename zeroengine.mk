#
# SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
# SPDX-License-Identifier: Apache-2.0
#

PRODUCT_PACKAGES += \
    ZeroEngine

# zeroengined: ZeroEngine's kernel writes and game skin loop in a process of their own. A build with
# ZEROONE_RUST_NATIVE := false leaves it out, and ZeroEngine does the work in its own process.
ifneq ($(ZEROONE_RUST_NATIVE),false)
PRODUCT_PACKAGES += \
    zeroengined
endif
