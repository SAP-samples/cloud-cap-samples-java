using my.bookshop from '../db/notes';

@path: 'notes'
service NotesService @(requires: 'any') {
  @restrict: [
    {
      grant: '*',
      to: 'authenticated-user',
      where: (createdBy = $user)
    },
    {
      grant: '*',
      to: 'admin',
    }
  ]
  entity Notes as projection on bookshop.Notes;
}
