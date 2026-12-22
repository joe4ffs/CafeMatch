import type { Coordinates } from "@/types/cafe";

export interface Area {
  id: string;
  name: string;
  coords: Coordinates;
}

/** Approximate centres of well-known Dhaka neighbourhoods, for people who can't or won't share GPS. */
export const AREAS: Area[] = [
  { id: "banani", name: "Banani", coords: { lat: 23.7937, lng: 90.4043 } },
  { id: "bashundhara", name: "Bashundhara R/A", coords: { lat: 23.8193, lng: 90.4526 } },
  { id: "badda", name: "Badda", coords: { lat: 23.7806, lng: 90.4265 } },
  { id: "dhaka-university", name: "Dhaka University", coords: { lat: 23.734, lng: 90.3928 } },
  { id: "dhanmondi", name: "Dhanmondi", coords: { lat: 23.7461, lng: 90.3742 } },
  { id: "farmgate", name: "Farmgate", coords: { lat: 23.7561, lng: 90.3872 } },
  { id: "gulshan", name: "Gulshan", coords: { lat: 23.7925, lng: 90.4078 } },
  { id: "khilgaon", name: "Khilgaon", coords: { lat: 23.7516, lng: 90.425 } },
  { id: "lalmatia", name: "Lalmatia", coords: { lat: 23.7559, lng: 90.3687 } },
  { id: "mirpur", name: "Mirpur", coords: { lat: 23.8069, lng: 90.3687 } },
  { id: "mohakhali", name: "Mohakhali", coords: { lat: 23.7781, lng: 90.3995 } },
  { id: "mohammadpur", name: "Mohammadpur", coords: { lat: 23.7662, lng: 90.3589 } },
  { id: "motijheel", name: "Motijheel", coords: { lat: 23.733, lng: 90.4172 } },
  { id: "old-dhaka", name: "Old Dhaka", coords: { lat: 23.7104, lng: 90.4074 } },
  { id: "uttara", name: "Uttara", coords: { lat: 23.8728, lng: 90.3984 } },
];

export const areaById = (id: string | null | undefined) => AREAS.find((a) => a.id === id) ?? null;
