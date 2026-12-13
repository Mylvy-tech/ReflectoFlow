import { onUnmounted, ref } from 'vue';
import { getPublicJson } from '@/services/api';
import type { AddressResponse } from '@/types/addressResponse';

export function useAddressAutocomplete() {
    const suggestions = ref<AddressResponse[]>([]);
    const isLoading = ref(false);
    const hasError = ref(false);

    let debounceTimer: ReturnType<typeof setTimeout> | undefined;
    let requestId = 0;

    function searchAddress(text: string, lang: string) {
    clearTimeout(debounceTimer);

    const currentRequestId = ++requestId;

    suggestions.value = [];
    hasError.value = false;
    isLoading.value = false;

    const query = text.trim();

    if (query.length < 3 || query.length > 200) {
        return;
    }

    debounceTimer = setTimeout(async () => {
        isLoading.value = true;

        try {
            const params = new URLSearchParams({
                text: query,
                lang: lang,
            });

            const data = await getPublicJson<AddressResponse[]>(
                `/api/addresses/autocomplete?${params.toString()}`,
                lang,
            );

            if (currentRequestId === requestId) {
                suggestions.value = data.filter(address => address.formatted);

            }
        } catch (error) {
            if (currentRequestId === requestId) {
                hasError.value = true;
                suggestions.value = [];
            }
        } finally {
            if (currentRequestId === requestId) {
                isLoading.value = false;
            }
        }
    }, 300);
}

    function clearSuggestions() {
        clearTimeout(debounceTimer);
        requestId++;
        suggestions.value = [];
        isLoading.value = false;
        hasError.value = false;
    }
    onUnmounted(clearSuggestions);

    return {
        suggestions,
        isLoading,
        hasError,
        searchAddress,
        clearSuggestions,
    };
}