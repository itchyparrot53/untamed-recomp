// untamed - ReXGlue Recompiled Project

#include <rex/app/title_app.h>

#include "generated/default/untamed_init.h"

class UntamedApp : public rex::app::TitleApp {
 public:
  UntamedApp() : TitleApp("untamed", GetRecompiledModule()) {}
};

REX_TITLE_APP(UntamedApp)
