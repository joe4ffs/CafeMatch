"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

import { useAuth } from "@/components/auth/auth-provider";
import { fetchFavoriteIds, setFavorite } from "@/lib/api";

const IDS_KEY = ["favorites", "ids"] as const;

/** Saved place ids for the signed-in user (empty when signed out). */
export function useFavoriteIds() {
  const { accessToken } = useAuth();
  return useQuery({
    queryKey: IDS_KEY,
    queryFn: () => fetchFavoriteIds(accessToken!),
    enabled: accessToken != null,
    staleTime: 60_000,
  });
}

/** Save/unsave with an optimistic heart, rolled back if the server says no. */
export function useToggleFavorite() {
  const { accessToken } = useAuth();
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ placeId, saved }: { placeId: string; saved: boolean }) =>
      setFavorite(accessToken!, placeId, saved),
    onMutate: async ({ placeId, saved }) => {
      await queryClient.cancelQueries({ queryKey: IDS_KEY });
      const previous = queryClient.getQueryData<string[]>(IDS_KEY);
      queryClient.setQueryData<string[]>(IDS_KEY, (ids = []) =>
        saved ? [placeId, ...ids.filter((id) => id !== placeId)] : ids.filter((id) => id !== placeId),
      );
      return { previous };
    },
    onError: (_err, _vars, ctx) => queryClient.setQueryData(IDS_KEY, ctx?.previous),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["favorites"] }),
  });
}
