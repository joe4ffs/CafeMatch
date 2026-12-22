"use client";

import { useQuery } from "@tanstack/react-query";

import { fetchAppConfig } from "@/lib/api";

export function useAppConfig() {
  return useQuery({ queryKey: ["config"], queryFn: fetchAppConfig, staleTime: Infinity, retry: 0 });
}
