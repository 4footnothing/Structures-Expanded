package fourfootnothing.structuresexpanded.advancement;

// A chest or barrel placed by a structure template with its items already in it (no loot table): its first opening counts towards
// Robber / Plundered like a loot chest's (LockableContainerBlockEntityMixin, marked by StructureTemplateMixin).
public interface UnopenedContainer {

    void structuresexpanded$markUnopened();
}
