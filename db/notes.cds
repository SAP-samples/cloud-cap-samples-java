namespace my.bookshop;

using { cuid, managed } from '@sap/cds/common';

entity Notes: cuid, managed {
    note: String;
}
