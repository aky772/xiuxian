package dev.xiuxian;

import java.util.UUID;

public interface SectMember {
   UUID sectId();

   SectData.Sect sect();

   int realm();
}
